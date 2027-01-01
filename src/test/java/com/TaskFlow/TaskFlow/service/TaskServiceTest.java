package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.TaskFlow.TaskFlow.dto.request.CreateTaskRequest;
import com.TaskFlow.TaskFlow.dto.response.TaskResponse;
import com.TaskFlow.TaskFlow.entity.EnumPriorityTask;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.AccessDeniedException;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.mapper.TaskMapper;
import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;
import com.TaskFlow.TaskFlow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Long PROJECT_ID = 10L;
    private static final Long TASK_ID = 20L;
    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;
    private static final Long OTHER_MEMBER_ID = 3L;
    private static final Long OUTSIDER_ID = 4L;

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectMemberRepository projectMemberRepository;

    private TaskService taskService;
    private Task task;
    private User owner;
    private User member;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(projectRepository, taskRepository, userRepository, projectMemberRepository,
                new TaskMapper());

        owner = user(OWNER_ID);
        owner.setEmail("owner@example.com");
        member = user(MEMBER_ID);
        member.setName("Miembro");
        member.setEmail("member@example.com");

        Project project = new Project();
        project.setId(PROJECT_ID);
        project.setOwner(owner);

        task = new Task();
        task.setId(TASK_ID);
        task.setTitle("Tarea");
        task.setPriority(EnumPriorityTask.HIGH);
        task.setDueDate(LocalDateTime.of(2099, 1, 1, 10, 0));
        task.setProject(project);

        ProjectMember membership = new ProjectMember();
        membership.setProject(project);
        membership.setUser(member);

        // Compartidos por varias pruebas; no todas usan cada uno
        lenient().when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        lenient().when(taskRepository.findById(TASK_ID)).thenReturn(Optional.of(task));
        lenient().when(taskRepository.save(task)).thenReturn(task);
        lenient().when(userRepository.existsById(MEMBER_ID)).thenReturn(true);
        lenient().when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);
        lenient().when(projectMemberRepository.findByProjectIdAndUserId(PROJECT_ID, MEMBER_ID))
                .thenReturn(Optional.of(membership));
    }

    @Test
    void ownerCanViewTask() {
        assertEquals(TASK_ID, taskService.getTaskById(PROJECT_ID, TASK_ID, OWNER_ID).getId());
    }

    @Test
    void memberCanViewTask() {
        assertEquals(TASK_ID, taskService.getTaskById(PROJECT_ID, TASK_ID, MEMBER_ID).getId());
    }

    @Test
    void outsiderCannotViewTask() {
        assertThrows(AccessDeniedException.class,
                () -> taskService.getTaskById(PROJECT_ID, TASK_ID, OUTSIDER_ID));
    }

    @Test
    void ownerCanAssignTask() {
        taskService.assignedTask(MEMBER_ID, TASK_ID, OWNER_ID);

        assertSame(member, task.getAssignedTo());
        verify(taskRepository).save(task);
    }

    @Test
    void memberCannotAssignTask() {
        assertThrows(AccessDeniedException.class,
                () -> taskService.assignedTask(MEMBER_ID, TASK_ID, MEMBER_ID));
        assertNull(task.getAssignedTo());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void outsiderCannotAssignTask() {
        assertThrows(AccessDeniedException.class,
                () -> taskService.assignedTask(MEMBER_ID, TASK_ID, OUTSIDER_ID));
        assertNull(task.getAssignedTo());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void ownerWithoutMembershipCanAssignTaskToThemselves() {
        taskService.assignedTask(OWNER_ID, TASK_ID, OWNER_ID);

        assertSame(owner, task.getAssignedTo());
        verify(taskRepository).save(task);
    }

    @Test
    void ownerWithoutMembershipCanCreateTaskForThemselves() {
        when(userRepository.findByEmail("owner@example.com")).thenReturn(Optional.of(owner));
        when(taskRepository.save(any())).thenAnswer(call -> call.getArgument(0));

        taskService.createTask(newTaskFor("owner@example.com"), OWNER_ID);

        ArgumentCaptor<Task> saved = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(saved.capture());
        assertSame(owner, saved.getValue().getAssignedTo());
    }

    @Test
    void taskCannotBeAssignedToSomeoneWhoIsNotAMember() {
        assertThrows(ResourceNotFoundException.class,
                () -> taskService.assignedTask(OUTSIDER_ID, TASK_ID, OWNER_ID));
        assertThrows(IllegalArgumentException.class,
                () -> taskService.createTask(newTaskFor("outsider@example.com"), OWNER_ID));
        assertNull(task.getAssignedTo());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void ownerCanUnassignTask() {
        task.setAssignedTo(member);

        taskService.dassignedTask(TASK_ID, MEMBER_ID, OWNER_ID);

        assertNull(task.getAssignedTo());
        verify(taskRepository).save(task);
    }

    @Test
    void assigneeCanUnassignThemselves() {
        task.setAssignedTo(member);

        taskService.dassignedTask(TASK_ID, MEMBER_ID, MEMBER_ID);

        assertNull(task.getAssignedTo());
        verify(taskRepository).save(task);
    }

    @Test
    void otherMemberCannotUnassignTask() {
        task.setAssignedTo(member);

        assertThrows(AccessDeniedException.class,
                () -> taskService.dassignedTask(TASK_ID, MEMBER_ID, OTHER_MEMBER_ID));
        assertSame(member, task.getAssignedTo());
        verify(taskRepository, never()).save(any());
    }

    @Test
    void assigningATaskReturnsItsAssignee() {
        assertAssignee(taskService.assignedTask(MEMBER_ID, TASK_ID, OWNER_ID),
                MEMBER_ID, "Miembro", "member@example.com");
    }

    @Test
    void ownerCanPassATaskToAnotherPerson() {
        task.setAssignedTo(owner);

        taskService.assignedTask(MEMBER_ID, TASK_ID, OWNER_ID);

        assertSame(member, task.getAssignedTo());
        verify(taskRepository).save(task);
    }

    @Test
    void taskWithoutAssigneeReturnsNullAssigneeFields() {
        assertAssignee(taskService.getTaskById(PROJECT_ID, TASK_ID, OWNER_ID), null, null, null);
    }

    @Test
    void unassigningATaskClearsItsAssigneeFields() {
        task.setAssignedTo(member);

        assertAssignee(taskService.dassignedTask(TASK_ID, MEMBER_ID, OWNER_ID), null, null, null);
    }

    private static void assertAssignee(TaskResponse response, Long id, String name, String email) {
        assertEquals(id, response.getAssigneeId());
        assertEquals(name, response.getAssigneeName());
        assertEquals(email, response.getAssigneeEmail());
    }

    private static CreateTaskRequest newTaskFor(String assigneeEmail) {
        return new CreateTaskRequest(PROJECT_ID, assigneeEmail, "Tarea", null, "HIGH",
                LocalDateTime.of(2099, 1, 1, 10, 0));
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }
}
