package com.TaskFlow.TaskFlow.service;

import com.TaskFlow.TaskFlow.dto.request.ChangeStatusRequest;
import com.TaskFlow.TaskFlow.dto.request.CreateTaskRequest;
import com.TaskFlow.TaskFlow.dto.request.UpdateTaskRequest;
import com.TaskFlow.TaskFlow.dto.response.ProjectProgressResponse;
import com.TaskFlow.TaskFlow.dto.response.TaskResponse;
import com.TaskFlow.TaskFlow.dto.response.TaskSummaryResponse;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.mapper.TaskMapper;
import com.TaskFlow.TaskFlow.entity.EnumPriorityTask;
import com.TaskFlow.TaskFlow.entity.EnumTaskStatus;

import jakarta.transaction.Transactional;

import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.exception.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.stream.Collectors;

import com.TaskFlow.TaskFlow.entity.User;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;

@Service
public class TaskService {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskMapper taskMapper;

    public TaskService(ProjectRepository projectRepository,
            TaskRepository taskRepository,
            UserRepository userRepository,
            ProjectMemberRepository projectMemberRepository,
            TaskMapper taskMapper) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.taskMapper = taskMapper;
    }

    @Transactional
    public TaskResponse createTask(CreateTaskRequest request, Long userId) throws AccessDeniedException {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado"));

        validateOwnership(project, userId);
        if (request.getDueDate() != null) {
            validateDueDate(request.getDueDate());
        }

        Task task = taskMapper.toEntity(request, project);

        if (request.getAssigneeEmail() != null) {
            assignUserToTask(task, project, request.getAssigneeEmail());
        }

        Task taskSaved = taskRepository.save(task);
        return taskMapper.toResponse(taskSaved);
    }

    @Transactional
    public TaskResponse updateTask(Long taskId, UpdateTaskRequest request, Long userId) throws AccessDeniedException {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        validateOwnership(task.getProject(), user.getId());
        if (request.getDueDate() != null) {
            validateDueDate(request.getDueDate(), task);
        }

        Optional.ofNullable(request.getTitle()).ifPresent(task::setTitle);
        Optional.ofNullable(request.getDescription()).ifPresent(task::setDescription);
        Optional.ofNullable(request.getStatus())
                .ifPresent(status -> task.setStatus(EnumTaskStatus.valueOf(status.toUpperCase())));
        Optional.ofNullable(request.getPriority())
                .ifPresent(priority -> task.setPriority(EnumPriorityTask.valueOf(priority)));
        Optional.ofNullable(request.getDueDate()).ifPresent(task::setDueDate);

        taskRepository.save(task);

        return taskMapper.toResponse(task);
    }

    @Transactional
    public void delteTask(Long taskId, Long userId) throws AccessDeniedException {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));

        validateOwnership(task.getProject(), user.getId());

        taskRepository.delete(task);

    }

    public TaskResponse changeStatus(Long taskId, ChangeStatusRequest request, Long userId) throws AccessDeniedException {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));

        boolean isMember = projectMemberRepository.existsByProjectIdAndUserId(task.getProject().getId(),
                userId);
        boolean isOwner = task.getProject().getOwner().getId().equals(userId);

        if (!isMember && !isOwner) {
            throw new AccessDeniedException("No tienes permiso para cambiar el estado");
        }
        try {
            task.setStatus(EnumTaskStatus.valueOf(request.getStatus().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Estado no valido: " + request.getStatus());
        }

        taskRepository.save(task);

        return taskMapper.toResponse(task);
    }

    public List<TaskResponse> getAllMyTask(Long userId, Long projectId) {
        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Usuario no encontrado");
        }

        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Proyecto no encontrado");
        }

        List<Task> listTask = taskRepository.findAllTasksForUserByProject(userId, projectId);

        if (listTask.isEmpty()) {
            return new ArrayList<>();
        }

        return listTask.stream()
                .map(task -> taskMapper.toResponse(task))
                .collect(Collectors.toList());
    }

    public TaskResponse getTaskById(Long projectId, Long taskId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado"));

        if (!project.getOwner().getId().equals(requesterId)
                && !projectMemberRepository.existsByProjectIdAndUserId(projectId, requesterId)) {
            throw new AccessDeniedException("No tienes permiso para ver esta tarea");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));
        if (!task.getProject().getId().equals(project.getId())) {
            throw new AccessDeniedException("La tarea no pertenece al proyecto");
        }
        return taskMapper.toResponse(task);
    }

    /** Busca en un proyecto; un filtro null no se aplica. */
    public Slice<TaskSummaryResponse> searchTasks(Long projectId, EnumTaskStatus status, Long assigneeId, String text,
            Pageable pageable, Long requesterId) {
        validateAccess(projectId, requesterId);
        return taskRepository.search(projectId, status, assigneeId, text == null ? "" : text, pageable);
    }

    public ProjectProgressResponse getProgress(Long projectId, Long requesterId) {
        validateAccess(projectId, requesterId);
        return taskRepository.summarize(projectId, LocalDateTime.now());
    }

    @Transactional
    public TaskResponse assignedTask(Long userId, Long taskId, Long requesterId) throws AccessDeniedException {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));

        if (!task.getProject().getOwner().getId().equals(requesterId)) {
            throw new AccessDeniedException("Solo el propietario puede asignar tareas");
        }

        // El propietario puede recibir tareas aunque no tenga fila en project_members
        User owner = task.getProject().getOwner();
        User assignee = owner.getId().equals(userId)
                ? owner
                : projectMemberRepository.findByProjectIdAndUserId(task.getProject().getId(), userId)
                        .map(ProjectMember::getUser)
                        .orElseThrow(() -> new ResourceNotFoundException("El usuario no es colaborador del proyecto"));

        if (task.getAssignedTo() != null) {
            throw new AccessDeniedException("La tarea ya tiene un usuario asignado");
        }

        task.setAssignedTo(assignee);

        taskRepository.save(task);

        return taskMapper.toResponse(task);
    }

    @Transactional
    public TaskResponse dassignedTask(Long taskId, Long userId, Long requesterId) throws AccessDeniedException {

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Tarea no encontrada"));

        boolean isOwner = task.getProject().getOwner().getId().equals(requesterId);
        boolean isAssignee = task.getAssignedTo() != null && task.getAssignedTo().getId().equals(requesterId);

        if (!isOwner && !isAssignee) {
            throw new AccessDeniedException("No tienes permiso para desasignar esta tarea");
        }

        if (task.getAssignedTo() == null) {
            throw new ResourceNotFoundException("No hay ningun usuario asignado");
        }

        if (!userRepository.existsById(userId)) {
            throw new ResourceNotFoundException("Usuario no encontrado");
        }

        if(!task.getAssignedTo().getId().equals(userId)) {
            throw new AccessDeniedException("No tienes permiso para desasignar esta tarea");
        }

        task.setAssignedTo(null);

        return taskMapper.toResponse(taskRepository.save(task));
    }

    private void validateAccess(Long projectId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado"));
        if (!project.getOwner().getId().equals(requesterId)
                && !projectMemberRepository.existsByProjectIdAndUserId(projectId, requesterId)) {
            throw new AccessDeniedException("No tienes permiso para ver este proyecto");
        }
    }

    private void validateOwnership(Project project, Long userId) throws AccessDeniedException {
        if (!project.getOwner().getId().equals(userId)) {
            throw new AccessDeniedException("No tienes permiso para agregar tareas");
        }
    }

    private void validateDueDate(LocalDateTime dueDate) {
        if (dueDate.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("La fecha de vencimiento debe ser futura");
        }
    }

    private void validateDueDate(LocalDateTime dueDate, Task task) {
        if (dueDate.isBefore(task.getCreatedDate())) {
            throw new IllegalArgumentException("La fecha de vencimiento debe ser futura");
        }
    }

    private void assignUserToTask(Task task, Project project, String email) {
        if (!email.equals(project.getOwner().getEmail())
                && !projectMemberRepository.existsByProjectIdAndUserEmail(project.getId(), email)) {
            throw new IllegalArgumentException("El usuario asignado no es miembro del proyecto");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        task.setAssignedTo(user);
    }
}
