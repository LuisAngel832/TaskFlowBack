package com.TaskFlow.TaskFlow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.TaskFlow.TaskFlow.dto.request.CreateApiTokenRequest;
import com.TaskFlow.TaskFlow.entity.EnumTaskStatus;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.Role;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.security.JwtService;
import com.TaskFlow.TaskFlow.service.ApiTokenService;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema.CallToolRequest;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;
import io.modelcontextprotocol.spec.McpSchema.Tool;

/** Usa /mcp como lo haría una IA: con el cliente oficial de MCP y contra un PostgreSQL real. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(EmbeddedPostgresConfig.class)
class McpServerTest {

    @LocalServerPort
    private int port;
    @Autowired
    private TestRestTemplate http;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private ApiTokenService apiTokenService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private ProjectMemberRepository projectMemberRepository;
    @Autowired
    private TaskRepository taskRepository;

    private User owner;
    private User member;
    private Project project;

    @BeforeEach
    void setUp() {
        // El servidor atiende en otro hilo, así que los datos se guardan de verdad y hay que vaciarlos
        jdbcTemplate.execute("TRUNCATE users CASCADE");
        owner = saveUser("owner");
        member = saveUser("member");
        project = saveProject(owner, member);
    }

    @Test
    void anAiCreatesEditsAndFollowsATask() throws Exception {
        try (McpSyncClient ai = connect(owner)) {
            JsonNode created = call(ai, "create_task", Map.of("projectId", project.getId(), "title", "Revisar el README"));
            Long taskId = created.path("id").asLong();
            assertEquals("MEDIUM", created.path("priority").asText());
            assertTrue(created.path("dueDate").isNull());

            call(ai, "update_task", Map.of("taskId", taskId, "priority", "HIGH", "dueDate", "2099-01-31T18:00:00"));
            call(ai, "change_task_status", Map.of("taskId", taskId, "status", "DONE"));

            JsonNode task = call(ai, "get_task", Map.of("projectId", project.getId(), "taskId", taskId));
            assertEquals("Revisar el README", task.path("taskName").asText());
            assertEquals("HIGH", task.path("priority").asText());
            assertEquals("DONE", task.path("status").asText());
            assertEquals("2099-01-31T18:00", task.path("dueDate").asText());
        }
        assertEquals("owner@example.com", jdbcTemplate.queryForObject("SELECT created_by FROM tasks", String.class));
    }

    @Test
    void anAiFiltersTheTasksAndSeesTheProgress() throws Exception {
        saveTask("Lista", EnumTaskStatus.DONE, null, null);
        saveTask("Vencida al 100%", EnumTaskStatus.IN_PROGRESS, LocalDateTime.of(2020, 1, 1, 10, 0), member);
        saveTask("Sin fecha", EnumTaskStatus.TO_DO, null, null);

        try (McpSyncClient ai = connect(member)) {
            Long id = project.getId();
            assertEquals("[\"Sin fecha\",\"Vencida al 100%\"] true", titles(ai, Map.of("projectId", id, "limit", 2)));
            assertEquals("[\"Lista\"] false", titles(ai, Map.of("projectId", id, "limit", 2, "page", 2)));
            assertEquals("[\"Lista\"] false", titles(ai, Map.of("projectId", id, "status", "DONE")));
            assertEquals("[\"Vencida al 100%\"] false", titles(ai, Map.of("projectId", id, "assignedToMe", true)));
            assertEquals("[\"Sin fecha\"] false", titles(ai, Map.of("projectId", id, "text", "FECHA")));
            assertEquals("[\"Vencida al 100%\"] false", titles(ai, Map.of("projectId", id, "text", "%")));

            assertEquals("{\"total\":3,\"toDo\":1,\"inProgress\":1,\"done\":1,\"overdue\":1,\"unassigned\":1}",
                    call(ai, "project_progress", Map.of("projectId", id)).toString());
        }
    }

    @Test
    void anAiHasThePermissionsOfItsUser() throws Exception {
        Task task = saveTask("Tarea", EnumTaskStatus.TO_DO, null, null);

        try (McpSyncClient ai = connect(member)) {
            call(ai, "change_task_status", Map.of("taskId", task.getId(), "status", "DONE"));
            rejected(ai, "create_task", Map.of("projectId", project.getId(), "title", "Otra"));
            rejected(ai, "update_task", Map.of("taskId", task.getId(), "title", "Otra"));
        }
        try (McpSyncClient ai = connect(saveUser("outsider"))) {
            assertEquals("[]", call(ai, "list_projects", Map.of()).toString());
            assertEquals("No tienes permiso para ver este proyecto",
                    rejected(ai, "list_tasks", Map.of("projectId", project.getId())));
            rejected(ai, "project_progress", Map.of("projectId", project.getId()));
            rejected(ai, "get_task", Map.of("projectId", project.getId(), "taskId", task.getId()));
            rejected(ai, "change_task_status", Map.of("taskId", task.getId(), "status", "TO_DO"));
        }
        assertEquals("Tarea DONE", jdbcTemplate.queryForObject("SELECT title || ' ' || status FROM tasks", String.class));
    }

    @Test
    void anAiPassesATaskToAnotherPerson() throws Exception {
        Task task = saveTask("Tarea", EnumTaskStatus.TO_DO, null, owner);
        Map<String, Object> toMember = Map.of("taskId", task.getId(), "userId", member.getId());

        try (McpSyncClient ai = connect(member)) {
            assertEquals(List.of("owner@example.com", "member@example.com"),
                    call(ai, "list_members", Map.of("projectId", project.getId())).findValuesAsText("email"));
            assertEquals("Solo el propietario puede asignar tareas", rejected(ai, "assign_task", toMember));
        }
        User outsider = saveUser("outsider");
        try (McpSyncClient ai = connect(outsider)) {
            rejected(ai, "list_members", Map.of("projectId", project.getId()));
            rejected(ai, "assign_task", toMember);
        }
        try (McpSyncClient ai = connect(owner)) {
            assertEquals("member@example.com", call(ai, "assign_task", toMember).path("assigneeEmail").asText());
            assertEquals("El usuario no es colaborador del proyecto",
                    rejected(ai, "assign_task", Map.of("taskId", task.getId(), "userId", outsider.getId())));
        }
        assertEquals(member.getId(), jdbcTemplate.queryForObject("SELECT assigned_to FROM tasks", Long.class));
    }

    @Test
    void anAiGetsTheReasonWhenItsDataIsWrong() {
        Long id = project.getId();
        try (McpSyncClient ai = connect(owner)) {
            assertEquals("title: El título de la tarea no puede estar vacío",
                    rejected(ai, "create_task", Map.of("projectId", id, "title", " ")));
            assertEquals("La fecha de vencimiento debe ser futura",
                    rejected(ai, "create_task", Map.of("projectId", id, "title", "Tarea", "dueDate", "2020-01-01T10:00:00")));
            assertTrue(rejected(ai, "create_task", Map.of("projectId", id, "title", "Tarea", "dueDate", "mañana"))
                    .contains("2027-01-31T18:00:00"));
            assertTrue(rejected(ai, "create_task", Map.of("projectId", id, "title", "Tarea", "priority", "URGENTE"))
                    .contains("priority"));
        }
        assertEquals(0, taskRepository.count());
    }

    @Test
    void anAiCannotDeleteAnything() {
        try (McpSyncClient ai = connect(owner)) {
            assertEquals(Set.of("list_projects", "list_members", "list_tasks", "get_task", "project_progress",
                    "create_task", "update_task", "change_task_status", "assign_task"),
                    ai.listTools().tools().stream().map(Tool::name).collect(Collectors.toSet()));
        }
    }

    @Test
    void anAiKnowsWhichActionsReplaceData() {
        try (McpSyncClient ai = connect(owner)) {
            assertEquals(Set.of("update_task", "change_task_status", "assign_task"),
                    ai.listTools().tools().stream().filter(tool -> tool.annotations().destructiveHint())
                            .map(Tool::name).collect(Collectors.toSet()));
        }
    }

    @Test
    void aPersonalTokenOnlyWorksOnTheAiEntry() {
        String token = tokenFor(owner);

        assertEquals(405, send(HttpMethod.GET, "/mcp", token, null).getStatusCode().value()); // la reconoce, pero solo admite POST
        assertEquals(401, send(HttpMethod.GET, "/mcp", "tfk_inventado", null).getStatusCode().value());
        assertEquals(401, send(HttpMethod.GET, "/api/v1/projects/all", token, null).getStatusCode().value());
        assertEquals(401, send(HttpMethod.POST, "/api/v1/tokens", token, Map.of("name", "Otro")).getStatusCode().value());
    }

    @Test
    void aRevokedTokenStopsWorking() {
        String session = jwtService.generateToken(owner);
        JsonNode created = send(HttpMethod.POST, "/api/v1/tokens", session, Map.of("name", "Claude")).getBody();
        String token = created.path("token").asText();
        String url = "/api/v1/tokens/" + created.path("id").asLong();
        assertEquals(405, send(HttpMethod.GET, "/mcp", token, null).getStatusCode().value());

        assertEquals(404, send(HttpMethod.DELETE, url, jwtService.generateToken(member), null).getStatusCode().value());
        assertEquals(204, send(HttpMethod.DELETE, url, session, null).getStatusCode().value());

        assertEquals(401, send(HttpMethod.GET, "/mcp", token, null).getStatusCode().value());
    }

    @Test
    void aWrongRequestDoesNotShowInternalDetails() {
        ResponseEntity<JsonNode> response = send(HttpMethod.POST, "/mcp", tokenFor(owner), Map.of());

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().has("jsonRpcError"));
        assertFalse(response.getBody().has("stackTrace"));
    }

    private McpSyncClient connect(User user) {
        String token = tokenFor(user);
        McpSyncClient ai = McpClient.sync(HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .addHttpRequestCustomizer((request, method, uri, body, context) -> request.header("Authorization", "Bearer " + token))
                .build()).build();
        ai.initialize();
        return ai;
    }

    private JsonNode call(McpSyncClient ai, String tool, Map<String, Object> args) throws Exception {
        CallToolResult result = ai.callTool(new CallToolRequest(tool, args, null));
        assertEquals(false, result.isError(), () -> text(result));
        return objectMapper.readTree(text(result));
    }

    private String rejected(McpSyncClient ai, String tool, Map<String, Object> args) {
        CallToolResult result = ai.callTool(new CallToolRequest(tool, args, null));
        assertEquals(true, result.isError(), () -> text(result));
        return text(result);
    }

    private static String text(CallToolResult result) {
        return ((TextContent) result.content().get(0)).text();
    }

    /** Títulos que ve la IA y si le dicen que hay más. */
    private String titles(McpSyncClient ai, Map<String, Object> args) throws Exception {
        JsonNode result = call(ai, "list_tasks", args);
        return objectMapper.valueToTree(result.path("tasks").findValuesAsText("title")) + " " + result.path("hasMore");
    }

    private ResponseEntity<JsonNode> send(HttpMethod method, String path, String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(path, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private String tokenFor(User user) {
        return apiTokenService.createToken(new CreateApiTokenRequest("IA", null), user).getToken();
    }

    private User saveUser(String name) {
        User user = new User();
        user.setName(name);
        user.setEmail(name + "@example.com");
        user.setPasswordHash("hash-de-prueba");
        user.setRoles(Set.of(Role.USER));
        return userRepository.save(user);
    }

    private Project saveProject(User projectOwner, User projectMember) {
        Project saved = new Project();
        saved.setName("Proyecto");
        saved.setOwner(projectOwner);
        saved = projectRepository.save(saved);

        ProjectMember membership = new ProjectMember();
        membership.setProject(saved);
        membership.setUser(projectMember);
        projectMemberRepository.save(membership);
        return saved;
    }

    private Task saveTask(String title, EnumTaskStatus status, LocalDateTime dueDate, User assignee) {
        Task task = new Task();
        task.setTitle(title);
        task.setStatus(status);
        task.setDueDate(dueDate);
        task.setProject(project);
        task.setAssignedTo(assignee);
        return taskRepository.save(task);
    }
}
