package com.TaskFlow.TaskFlow.mcp;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.TaskFlow.TaskFlow.dto.request.ChangeStatusRequest;
import com.TaskFlow.TaskFlow.dto.request.CreateTaskRequest;
import com.TaskFlow.TaskFlow.dto.request.UpdateTaskRequest;
import com.TaskFlow.TaskFlow.dto.response.TaskSummaryResponse;
import com.TaskFlow.TaskFlow.entity.EnumTaskStatus;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.AccessDeniedException;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.service.ProjectService;
import com.TaskFlow.TaskFlow.service.TaskService;

import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.Tool;
import io.modelcontextprotocol.spec.McpSchema.ToolAnnotations;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

/** Acciones que puede usar una IA. Llaman a los mismos servicios que la API, con los permisos del dueño del token. */
@Component
public class TaskTools {

    private static final Logger log = LoggerFactory.getLogger(TaskTools.class);

    private static final Map<String, Object> PROJECT_ID = integer("ID del proyecto", 1, null);
    private static final Map<String, Object> TASK_ID = integer("ID de la tarea", 1, null);
    private static final Map<String, Object> TITLE = text("Título, hasta 100 caracteres");
    private static final Map<String, Object> DESCRIPTION = text("Qué hay que hacer");
    private static final Map<String, Object> PRIORITY = oneOf("Prioridad", "LOW", "MEDIUM", "HIGH");
    private static final Map<String, Object> DUE_DATE = text("Fecha límite sin zona horaria, como 2027-01-31T18:00:00");
    private static final Map<String, Object> STATUS = oneOf("Estado", "TO_DO", "IN_PROGRESS", "DONE");

    private final ProjectService projectService;
    private final TaskService taskService;
    private final ObjectMapper objectMapper;
    private final Validator validator;

    public TaskTools(ProjectService projectService, TaskService taskService, ObjectMapper objectMapper, Validator validator) {
        this.projectService = projectService;
        this.taskService = taskService;
        this.objectMapper = objectMapper;
        this.validator = validator;
    }

    public List<SyncToolSpecification> all() {
        return List.of(
                reads("list_projects", "Ver proyectos",
                        "Lista los proyectos del usuario, propios o en los que participa.",
                        schema(List.of(), Map.of()),
                        (user, args) -> projectService.getAllMyProjects(user.getId())),
                reads("list_members", "Ver miembros",
                        "Lista a las personas de un proyecto, incluido el dueño, con su userId y su correo.",
                        schema(List.of("projectId"), map("projectId", PROJECT_ID)),
                        (user, args) -> projectService.getMembers(id(args, "projectId"), user.getId())),
                reads("list_tasks", "Ver tareas",
                        "Lista las tareas de un proyecto en forma breve, primero las más nuevas. Usa los filtros para pedir solo las necesarias. Si hasMore es true, hay más en la página siguiente.",
                        schema(List.of("projectId"), map("projectId", PROJECT_ID, "status", STATUS,
                                "assignedToMe", map("type", "boolean", "description", "true para ver solo las asignadas al usuario"),
                                "text", text("Texto que debe aparecer en el título"),
                                "limit", integer("Tareas por página; 50 si no se indica", 1, 100),
                                "page", integer("Página, desde 1", 1, 100_000))),
                        this::listTasks),
                reads("get_task", "Ver una tarea", "Devuelve una tarea con su descripción y la persona asignada.",
                        schema(List.of("projectId", "taskId"), map("projectId", PROJECT_ID, "taskId", TASK_ID)),
                        (user, args) -> taskService.getTaskById(id(args, "projectId"), id(args, "taskId"), user.getId())),
                reads("project_progress", "Ver el avance",
                        "Cuenta las tareas de un proyecto por estado, las vencidas y las que no tienen a nadie asignado.",
                        schema(List.of("projectId"), map("projectId", PROJECT_ID)),
                        (user, args) -> taskService.getProgress(id(args, "projectId"), user.getId())),
                adds("create_task", "Crear una tarea",
                        "Crea una tarea. Solo puede hacerlo el dueño del proyecto. Sin prioridad queda en MEDIUM; la fecha es opcional.",
                        schema(List.of("projectId", "title"), map("projectId", PROJECT_ID, "title", TITLE,
                                "description", DESCRIPTION, "priority", PRIORITY, "dueDate", DUE_DATE,
                                "assigneeEmail", text("Correo de una persona del proyecto, de list_members"))),
                        (user, args) -> taskService.createTask(read(args, CreateTaskRequest.class), user.getId())),
                changes("update_task", "Editar una tarea",
                        "Cambia solo los datos indicados. Solo puede hacerlo el dueño del proyecto. Para el estado usa change_task_status.",
                        schema(List.of("taskId"), map("taskId", TASK_ID, "title", TITLE, "description", DESCRIPTION,
                                "priority", PRIORITY, "dueDate", DUE_DATE)),
                        (user, args) -> taskService.updateTask(id(args, "taskId"), read(args, UpdateTaskRequest.class), user.getId())),
                changes("change_task_status", "Cambiar el estado", "Mueve una tarea a TO_DO, IN_PROGRESS o DONE. Pueden hacerlo el dueño y los miembros del proyecto.",
                        schema(List.of("taskId", "status"), map("taskId", TASK_ID, "status", STATUS)),
                        (user, args) -> taskService.changeStatus(id(args, "taskId"), read(args, ChangeStatusRequest.class), user.getId())),
                changes("assign_task", "Asignar una tarea",
                        "Asigna una tarea a una persona del proyecto; si ya tenía a otra, la sustituye. Solo puede hacerlo el dueño del proyecto.",
                        schema(List.of("taskId", "userId"), map("taskId", TASK_ID, "userId", integer("ID de la persona, de list_members", 1, null))),
                        (user, args) -> taskService.assignedTask(id(args, "userId"), id(args, "taskId"), user.getId())));
    }

    private Object listTasks(User user, Map<String, Object> args) {
        String status = (String) args.get("status");
        int limit = ((Number) args.getOrDefault("limit", 50)).intValue();
        int page = ((Number) args.getOrDefault("page", 1)).intValue();
        Slice<TaskSummaryResponse> tasks = taskService.searchTasks(id(args, "projectId"),
                status == null ? null : EnumTaskStatus.valueOf(status),
                Boolean.TRUE.equals(args.get("assignedToMe")) ? user.getId() : null,
                (String) args.get("text"), PageRequest.of(page - 1, limit), user.getId());
        return map("tasks", tasks.getContent(), "hasMore", tasks.hasNext());
    }

    /** Pasa los datos a la misma clase que usa el controlador, con sus mismas validaciones. */
    private <T> T read(Map<String, Object> args, Class<T> type) {
        T request;
        try {
            request = objectMapper.convertValue(args, type);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Algún dato no es válido. La fecha debe ser como 2027-01-31T18:00:00, sin zona horaria");
        }
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(violations.stream()
                    .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
        return request;
    }

    /** La IA recibe el motivo de un rechazo para poder corregirse, pero no los detalles de un fallo interno. */
    private CallToolResult run(String name, BiFunction<User, Map<String, Object>, Object> action, Map<String, Object> args) {
        try {
            User user = (User) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            return answer(objectMapper.writeValueAsString(action.apply(user, args == null ? Map.of() : args)), false);
        } catch (AccessDeniedException | ResourceNotFoundException | IllegalArgumentException e) {
            return answer(e.getMessage(), true);
        } catch (Exception e) {
            log.error("Falló la acción {}", name, e);
            return answer("No se pudo completar la acción", true);
        }
    }

    private static CallToolResult answer(String text, boolean isError) {
        return CallToolResult.builder().addTextContent(text).isError(isError).build();
    }

    private SyncToolSpecification reads(String name, String title, String description, Map<String, Object> schema,
            BiFunction<User, Map<String, Object>, Object> action) {
        return tool(name, title, description, true, false, schema, action);
    }

    private SyncToolSpecification adds(String name, String title, String description, Map<String, Object> schema,
            BiFunction<User, Map<String, Object>, Object> action) {
        return tool(name, title, description, false, false, schema, action);
    }

    /** Sustituye datos sin guardar los anteriores. Una IA puede usar este aviso para pedir confirmación al usuario. */
    private SyncToolSpecification changes(String name, String title, String description, Map<String, Object> schema,
            BiFunction<User, Map<String, Object>, Object> action) {
        return tool(name, title, description, false, true, schema, action);
    }

    private SyncToolSpecification tool(String name, String title, String description, boolean readOnly, boolean destructive,
            Map<String, Object> schema, BiFunction<User, Map<String, Object>, Object> action) {
        Tool tool = Tool.builder(name, schema)
                .title(title)
                .description(description)
                .annotations(ToolAnnotations.builder().readOnlyHint(readOnly).destructiveHint(destructive).build())
                .build();
        return new SyncToolSpecification(tool, (context, request) -> run(name, action, request.arguments()));
    }

    private static Long id(Map<String, Object> args, String name) {
        return ((Number) args.get(name)).longValue();
    }

    private static Map<String, Object> schema(List<String> required, Map<String, Object> properties) {
        return map("type", "object", "properties", properties, "required", required, "additionalProperties", false);
    }

    private static Map<String, Object> text(String description) {
        return map("type", "string", "description", description);
    }

    private static Map<String, Object> oneOf(String description, String... values) {
        return map("type", "string", "description", description, "enum", List.of(values));
    }

    private static Map<String, Object> integer(String description, Integer minimum, Integer maximum) {
        Map<String, Object> schema = map("type", "integer", "description", description, "minimum", minimum);
        if (maximum != null) {
            schema.put("maximum", maximum);
        }
        return schema;
    }

    // LinkedHashMap y no Map.of: así la IA recibe siempre los datos en el mismo orden
    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
