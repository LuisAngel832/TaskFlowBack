package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.TaskFlow.TaskFlow.dto.request.TransferOwnerRequest;
import com.TaskFlow.TaskFlow.dto.request.UpdateProjectRequest;
import com.TaskFlow.TaskFlow.dto.response.MemberResponse;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.AccessDeniedException;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.mapper.ProjectMapper;
import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
import com.TaskFlow.TaskFlow.repository.TaskRepository;
import com.TaskFlow.TaskFlow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final Long PROJECT_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final Long MEMBER_ID = 2L;
    private static final Long OUTSIDER_ID = 3L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private ProjectMemberRepository projectMemberRepository;
    @Mock
    private TaskRepository taskRepository;

    private ProjectService projectService;
    private Project project;

    @BeforeEach
    void setUp() {
        projectService = new ProjectService(userRepository, projectRepository, projectMemberRepository,
                taskRepository, new ProjectMapper());

        project = new Project();
        project.setId(PROJECT_ID);
        project.setName("Proyecto");
        project.setOwner(user(OWNER_ID, "owner@example.com"));
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
    }

    @Test
    void ownerCanViewProject() {
        assertEquals(PROJECT_ID, projectService.getProjectById(PROJECT_ID, OWNER_ID).getId());
    }

    @Test
    void memberCanViewProject() {
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);

        assertEquals(PROJECT_ID, projectService.getProjectById(PROJECT_ID, MEMBER_ID).getId());
    }

    @Test
    void outsiderCannotViewProject() {
        assertThrows(AccessDeniedException.class, () -> projectService.getProjectById(PROJECT_ID, OUTSIDER_ID));
    }

    @Test
    void ownerCanAddMember() {
        when(userRepository.findByEmail("new@example.com"))
                .thenReturn(Optional.of(user(OUTSIDER_ID, "new@example.com")));

        assertEquals(OUTSIDER_ID,
                projectService.addMemberToProject(PROJECT_ID, "new@example.com", OWNER_ID).getUserId());
        verify(projectMemberRepository).save(any(ProjectMember.class));
    }

    @Test
    void outsiderCannotAddThemselves() {
        assertThrows(AccessDeniedException.class,
                () -> projectService.addMemberToProject(PROJECT_ID, "outsider@example.com", OUTSIDER_ID));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void memberCannotAddOthers() {
        assertThrows(AccessDeniedException.class,
                () -> projectService.addMemberToProject(PROJECT_ID, "new@example.com", MEMBER_ID));
        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    void outsiderCannotUpdateProject() {
        assertThrows(AccessDeniedException.class, () -> projectService.updateProject(PROJECT_ID,
                "outsider@example.com", new UpdateProjectRequest("Otro", null)));
        verify(projectRepository, never()).save(any());
    }

    @Test
    void outsiderCannotDeleteProject() {
        assertThrows(AccessDeniedException.class,
                () -> projectService.deleteProject(PROJECT_ID, "outsider@example.com"));
        verify(projectRepository, never()).delete(any());
    }

    @Test
    void memberCanLeaveAndTheirTasksAreReleased() {
        ProjectMember membership = membershipOf(MEMBER_ID);
        Task task = taskAssignedTo(MEMBER_ID);

        projectService.removeMemberFromProject(PROJECT_ID, MEMBER_ID, MEMBER_ID);

        assertNull(task.getAssignedTo());
        verify(projectMemberRepository).delete(membership);
    }

    @Test
    void ownerCanExpelMemberAndTheirTasksAreReleased() {
        ProjectMember membership = membershipOf(MEMBER_ID);
        Task task = taskAssignedTo(MEMBER_ID);

        projectService.removeMemberFromProject(PROJECT_ID, MEMBER_ID, OWNER_ID);

        assertNull(task.getAssignedTo());
        verify(projectMemberRepository).delete(membership);
    }

    @Test
    void memberCannotExpelOthers() {
        assertThrows(AccessDeniedException.class,
                () -> projectService.removeMemberFromProject(PROJECT_ID, OUTSIDER_ID, MEMBER_ID));
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    void ownerCannotLeaveTheirProject() {
        assertThrows(IllegalArgumentException.class,
                () -> projectService.removeMemberFromProject(PROJECT_ID, OWNER_ID, OWNER_ID));
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    void ownerCannotExpelSomeoneWhoIsNotAMember() {
        assertThrows(ResourceNotFoundException.class,
                () -> projectService.removeMemberFromProject(PROJECT_ID, OUTSIDER_ID, OWNER_ID));
        verify(projectMemberRepository, never()).delete(any());
    }

    @Test
    void ownershipCannotBeTransferredToSomeoneWhoIsNotAMember() {
        when(userRepository.findByEmail("outsider@example.com"))
                .thenReturn(Optional.of(user(OUTSIDER_ID, "outsider@example.com")));

        assertThrows(IllegalArgumentException.class, () -> projectService.transferOwnership(
                new TransferOwnerRequest(PROJECT_ID, "outsider@example.com"), "owner@example.com"));
        assertEquals(OWNER_ID, project.getOwner().getId());
        verify(projectRepository, never()).save(any());
    }

    @Test
    void previousOwnerWithoutMembershipBecomesMemberAfterTransfer() {
        transferToMember();

        ArgumentCaptor<ProjectMember> saved = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(saved.capture());
        assertEquals(OWNER_ID, saved.getValue().getUser().getId());
        assertEquals(MEMBER_ID, project.getOwner().getId());
    }

    @Test
    void previousOwnerMembershipIsNotDuplicatedAfterTransfer() {
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, OWNER_ID)).thenReturn(true);

        transferToMember();

        verify(projectMemberRepository, never()).save(any());
        assertEquals(MEMBER_ID, project.getOwner().getId());
    }

    @Test
    void ownerWithoutMembershipAppearsAmongMembers() {
        when(projectMemberRepository.findMembersByProjectId(PROJECT_ID))
                .thenReturn(List.of(new MemberResponse(MEMBER_ID, "Miembro", "member@example.com", null)));

        assertEquals(List.of(OWNER_ID, MEMBER_ID), memberIdsSeenBy(OWNER_ID));
    }

    @Test
    void memberCanListMembersWithoutDuplicatingOwner() {
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);
        when(projectMemberRepository.findMembersByProjectId(PROJECT_ID))
                .thenReturn(List.of(new MemberResponse(OWNER_ID, "Propietario", "owner@example.com", null),
                        new MemberResponse(MEMBER_ID, "Miembro", "member@example.com", null)));

        assertEquals(List.of(OWNER_ID, MEMBER_ID), memberIdsSeenBy(MEMBER_ID));
    }

    @Test
    void outsiderCannotListMembers() {
        assertThrows(AccessDeniedException.class, () -> projectService.getMembers(PROJECT_ID, OUTSIDER_ID));
        verify(projectMemberRepository, never()).findMembersByProjectId(any());
    }

    private List<Long> memberIdsSeenBy(Long requesterId) {
        return projectService.getMembers(PROJECT_ID, requesterId).stream().map(MemberResponse::getUserId).toList();
    }

    private void transferToMember() {
        when(userRepository.findByEmail("member@example.com"))
                .thenReturn(Optional.of(user(MEMBER_ID, "member@example.com")));
        when(projectMemberRepository.existsByProjectIdAndUserId(PROJECT_ID, MEMBER_ID)).thenReturn(true);

        projectService.transferOwnership(new TransferOwnerRequest(PROJECT_ID, "member@example.com"),
                "owner@example.com");
    }

    private ProjectMember membershipOf(Long userId) {
        ProjectMember membership = new ProjectMember();
        when(projectMemberRepository.findByProjectIdAndUserId(PROJECT_ID, userId))
                .thenReturn(Optional.of(membership));
        return membership;
    }

    private Task taskAssignedTo(Long userId) {
        Task task = new Task();
        task.setAssignedTo(user(userId, "member@example.com"));
        when(taskRepository.findByProjectIdAndAssignedToId(PROJECT_ID, userId)).thenReturn(List.of(task));
        return task;
    }

    private static User user(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        return user;
    }
}
