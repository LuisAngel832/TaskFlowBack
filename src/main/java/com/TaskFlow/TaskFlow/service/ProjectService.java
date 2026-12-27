package com.TaskFlow.TaskFlow.service;

import com.TaskFlow.TaskFlow.exception.AccessDeniedException;
import java.time.LocalDateTime;

import com.TaskFlow.TaskFlow.dto.request.CreateProjectRequest;
import com.TaskFlow.TaskFlow.dto.request.TransferOwnerRequest;
import com.TaskFlow.TaskFlow.dto.request.UpdateProjectRequest;
import com.TaskFlow.TaskFlow.dto.response.AddMemberResponse;
import com.TaskFlow.TaskFlow.dto.response.MemberResponse;
import com.TaskFlow.TaskFlow.dto.response.ProjectResponse;
import com.TaskFlow.TaskFlow.dto.response.UpdateProjectResponse;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.mapper.ProjectMapper;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;

import jakarta.transaction.Transactional;

@Service
public class ProjectService {

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final TaskRepository taskRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(UserRepository userRepository,
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            TaskRepository taskRepository,
            ProjectMapper projectMapper) {
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.taskRepository = taskRepository;
        this.projectMapper = projectMapper;
    }

    @Transactional
    public ProjectResponse createProject(Long userId, CreateProjectRequest createProjectRequest) {
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("El propietario del proyecto no existe"));

        Project project = new Project();
        project.setName(createProjectRequest.getProjectName());
        project.setDescription(createProjectRequest.getDescription());
        project.setOwner(owner);

        Project projectSaved = projectRepository.save(project);

        ProjectMember member = new ProjectMember();
        member.setProject(projectSaved);
        member.setUser(owner);
        member.setJoinedAt(LocalDateTime.now());

        projectMemberRepository.save(member);

        return new ProjectResponse(
                projectSaved.getId(),
                projectSaved.getName(),
                projectSaved.getDescription(),
                projectSaved.getOwner().getEmail());
    }

    @Transactional
    public UpdateProjectResponse updateProject(Long projectId, String ownerEmail, UpdateProjectRequest projectRequest)
            throws AccessDeniedException {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        if (!project.getOwner().getEmail().equals(ownerEmail)) {
            throw new AccessDeniedException("No tienes permisos para actualizar este proyecto");
        }

        Optional.ofNullable(projectRequest.getProjectName()).ifPresent(project::setName);
        Optional.ofNullable(projectRequest.getDescription()).ifPresent(project::setDescription);

        Project updatedProject = projectRepository.save(project);
        return new UpdateProjectResponse(
                updatedProject.getId(),
                updatedProject.getName(),
                updatedProject.getDescription());
    }

    @Transactional
    public void deleteProject(Long projectId, String ownerEmail) throws AccessDeniedException {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        if (!project.getOwner().getEmail().equals(ownerEmail)) {
            throw new AccessDeniedException("No tienes permisos para eliminar este proyecto");
        }
        projectRepository.delete(project);
    }

    public ProjectResponse getProjectById(Long projectId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        if (!project.getOwner().getId().equals(requesterId)
                && !projectMemberRepository.existsByProjectIdAndUserId(projectId, requesterId)) {
            throw new AccessDeniedException("No tienes permisos para ver este proyecto");
        }

        return projectMapper.toResponse(project);
    }

    public List<ProjectResponse> getAllMyProjects(Long userId) {
        return projectRepository.findAllByUserIdInvolved(userId).stream()
                .map(project -> projectMapper.toResponse(project))
                .collect(Collectors.toList());
    }

    public List<MemberResponse> getMembers(Long projectId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        User owner = project.getOwner();
        if (!owner.getId().equals(requesterId)
                && !projectMemberRepository.existsByProjectIdAndUserId(projectId, requesterId)) {
            throw new AccessDeniedException("No tienes permisos para ver los miembros de este proyecto");
        }

        List<MemberResponse> members = new ArrayList<>(projectMemberRepository.findMembersByProjectId(projectId));

        // El propietario siempre aparece, aunque no tenga fila en project_members
        if (members.stream().noneMatch(member -> member.getUserId().equals(owner.getId()))) {
            members.add(0, new MemberResponse(owner.getId(), owner.getName(), owner.getEmail(), null));
        }

        return members;
    }

    @Transactional
    public AddMemberResponse addMemberToProject(Long projectId, String userEmail, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        if (!project.getOwner().getId().equals(requesterId)) {
            throw new AccessDeniedException("Solo el propietario puede agregar miembros");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario no existe"));

        if(user.getId().equals(project.getOwner().getId())) {
            throw new IllegalArgumentException("El propietario ya es miembro del proyecto");
        }

        if(projectMemberRepository.existsByProjectIdAndUserId(projectId, user.getId())) {
            throw new IllegalArgumentException("El usuario ya es miembro del proyecto");
        }

        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(user);
        member.setJoinedAt(LocalDateTime.now());

        projectMemberRepository.save(member);

        return new AddMemberResponse(
                project.getId(),
                user.getId(),
                member.getJoinedAt());
    }

    @Transactional
    public void removeMemberFromProject(Long projectId, Long userId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));

        Long ownerId = project.getOwner().getId();
        if (!ownerId.equals(requesterId) && !userId.equals(requesterId)) {
            throw new AccessDeniedException("Solo el propietario puede expulsar a otros miembros");
        }

        if (ownerId.equals(userId)) {
            throw new IllegalArgumentException(
                    "El propietario no puede salir del proyecto: debe transferirlo o eliminarlo");
        }

        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("El miembro no existe en el proyecto"));

        // Sus tareas quedan sin asignar para que el propietario pueda reasignarlas
        taskRepository.findByProjectIdAndAssignedToId(projectId, userId)
                .forEach(task -> task.setAssignedTo(null));

        projectMemberRepository.delete(member);
    }

    @Transactional
    public ProjectResponse transferOwnership(TransferOwnerRequest request, String currentOwnerEmail)
            throws AccessDeniedException {
        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Proyecto no encontrado"));

        if (!project.getOwner().getEmail().equals(currentOwnerEmail)) {
            throw new AccessDeniedException("Solo el propietario puede transferir el proyecto");
        }

        User newOwner = userRepository.findByEmail(request.getNewOwnerEmail())
                .orElseThrow(() -> new ResourceNotFoundException("El nuevo propietario no existe"));

        if (!projectMemberRepository.existsByProjectIdAndUserId(project.getId(), newOwner.getId())) {
            throw new IllegalArgumentException("El nuevo propietario debe ser miembro del proyecto");
        }

        // El propietario anterior sigue como miembro, aunque no tuviera fila en project_members
        User previousOwner = project.getOwner();
        if (!projectMemberRepository.existsByProjectIdAndUserId(project.getId(), previousOwner.getId())) {
            projectMemberRepository.save(new ProjectMember(project, previousOwner, LocalDateTime.now()));
        }

        project.setOwner(newOwner);
        projectRepository.save(project);

        return projectMapper.toResponse(project);
    }

}
