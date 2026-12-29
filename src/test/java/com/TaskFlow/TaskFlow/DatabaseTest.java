package com.TaskFlow.TaskFlow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.TaskFlow.TaskFlow.entity.EnumPriorityTask;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.Role;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;
import com.TaskFlow.TaskFlow.repository.UserRepository;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import jakarta.persistence.EntityManager;

/** Comprueba las consultas y las migraciones contra un PostgreSQL real. */
@SpringBootTest
@ActiveProfiles("test")
@Import(EmbeddedPostgresConfig.class)
@Transactional
class DatabaseTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private ProjectMemberRepository projectMemberRepository;
    @Autowired
    private TaskRepository taskRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EmbeddedPostgres postgres;
    @Autowired
    private Flyway flyway;

    @Test
    void listsOwnedAndJoinedProjectsOnce() {
        User owner = saveUser("owner", Role.USER);
        User member = saveUser("member", Role.USER);
        User outsider = saveUser("outsider", Role.USER);
        Project withoutMembers = saveProject(owner);
        Project withMembers = saveProject(owner);
        saveMember(withMembers, owner);
        saveMember(withMembers, member);
        writeAndClear();

        assertEquals(List.of(withoutMembers.getId(), withMembers.getId()), projectIdsOf(owner));
        assertEquals(List.of(withMembers.getId()), projectIdsOf(member));
        assertEquals(List.of(), projectIdsOf(outsider));
    }

    @Test
    void listsEveryTaskOnceForOwnerAndMembersOnly() {
        User owner = saveUser("owner", Role.USER);
        // Con dos roles, porque el listado los trae en la misma consulta y podría repetir la tarea
        User member = saveUser("member", Role.USER, Role.ADMIN);
        User outsider = saveUser("outsider", Role.USER);
        Project project = saveProject(owner);
        saveMember(project, owner);
        saveMember(project, member);
        Task assigned = saveTask(project, member);
        Task unassigned = saveTask(project, null);
        writeAndClear();

        assertEquals(List.of(assigned.getId(), unassigned.getId()), taskIdsSeenBy(owner, project));
        assertEquals(List.of(assigned.getId(), unassigned.getId()), taskIdsSeenBy(member, project));
        assertEquals(List.of(), taskIdsSeenBy(outsider, project));
    }

    @Test
    void deletingAProjectDeletesItsTasksAndMembers() {
        User owner = saveUser("owner", Role.USER);
        Project project = saveProject(owner);
        saveMember(project, owner);
        saveTask(project, owner);
        writeAndClear();

        projectRepository.deleteById(project.getId());
        writeAndClear();

        assertEquals(0, countByProject("tasks", project));
        assertEquals(0, countByProject("project_members", project));
    }

    @Test
    void rejectsAnUnknownTaskStatus() {
        Task task = saveTask(saveProject(saveUser("owner", Role.USER)), null);
        writeAndClear();

        assertThrows(DataIntegrityViolationException.class,
                () -> jdbcTemplate.update("UPDATE tasks SET status = 'OTRO' WHERE id = ?", task.getId()));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED) // CREATE DATABASE no se puede ejecutar en una transacción
    void upgradesADatabaseOlderThanFlywayKeepingItsRows() throws Exception {
        jdbcTemplate.execute("CREATE DATABASE anterior_a_flyway");
        DataSource olderDatabase = postgres.getDatabase("postgres", "anterior_a_flyway");
        try (Connection connection = olderDatabase.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V1__esquema_inicial.sql"));
        }
        JdbcTemplate olderJdbc = new JdbcTemplate(olderDatabase);
        olderJdbc.update("INSERT INTO users (name, email, password_hash) VALUES ('Ana', 'ana@example.com', 'hash')");
        olderJdbc.update("INSERT INTO projects (name, owner_id) SELECT 'Proyecto', id FROM users");
        olderJdbc.update("INSERT INTO tasks (title, due_date, project_id) SELECT 'Tarea', now(), id FROM projects");

        Flyway olderFlyway = Flyway.configure().dataSource(olderDatabase).baselineOnMigrate(true).load();
        olderFlyway.migrate();

        assertEquals(flyway.info().current().getVersion(), olderFlyway.info().current().getVersion());
        assertEquals("TO_DO", olderJdbc.queryForObject("SELECT status FROM tasks", String.class));
    }

    private User saveUser(String name, Role... roles) {
        User user = new User();
        user.setName(name);
        user.setEmail(name + "@example.com");
        user.setPasswordHash("hash-de-prueba");
        user.setRoles(Set.of(roles));
        return userRepository.save(user);
    }

    private Project saveProject(User owner) {
        Project project = new Project();
        project.setName("Proyecto");
        project.setOwner(owner);
        return projectRepository.save(project);
    }

    private void saveMember(Project project, User user) {
        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(user);
        projectMemberRepository.save(member);
    }

    private Task saveTask(Project project, User assignee) {
        Task task = new Task();
        task.setTitle("Tarea");
        task.setPriority(EnumPriorityTask.HIGH);
        task.setDueDate(LocalDateTime.of(2099, 1, 1, 10, 0));
        task.setProject(project);
        task.setAssignedTo(assignee);
        return taskRepository.save(task);
    }

    /** Envía los cambios a la base y vacía la caché, para que lo siguiente se lea de verdad. */
    private void writeAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private List<Long> projectIdsOf(User user) {
        return projectRepository.findAllByUserIdInvolved(user.getId()).stream()
                .map(Project::getId).sorted().toList();
    }

    private List<Long> taskIdsSeenBy(User user, Project project) {
        return taskRepository.findAllTasksForUserByProject(user.getId(), project.getId()).stream()
                .map(Task::getId).sorted().toList();
    }

    private int countByProject(String table, Project project) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE project_id = ?", Integer.class,
                project.getId());
    }
}
