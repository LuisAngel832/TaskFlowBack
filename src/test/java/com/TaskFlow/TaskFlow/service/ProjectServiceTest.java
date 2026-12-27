package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.TaskFlow.TaskFlow.dto.request.UpdateProjectRequest;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.AccessDeniedException;
import com.TaskFlow.TaskFlow.mapper.ProjectMapper;
import com.TaskFlow.TaskFlow.repository.ProjectMemberRepository;
import com.TaskFlow.TaskFlow.repository.ProjectRepository;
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

    private ProjectService projectService;

    @BeforeEach
    void setUp() {
        projectService = new ProjectService(userRepository, projectRepository, projectMemberRepository,
                new ProjectMapper());

        Project project = new Project();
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

    private static User user(Long id, String email) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        return user;
    }
}
