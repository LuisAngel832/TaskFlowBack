package com.TaskFlow.TaskFlow.repository;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.TaskFlow.TaskFlow.dto.response.MemberResponse;
import com.TaskFlow.TaskFlow.entity.ProjectMember;
import com.TaskFlow.TaskFlow.entity.ProjectMemberId;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, ProjectMemberId> {
    Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);
    boolean existsByProjectIdAndUserId(Long projectId, Long userId);
    boolean existsByProjectIdAndUserEmail(Long projectId, String email);

    @Query("SELECT new com.TaskFlow.TaskFlow.dto.response.MemberResponse(u.id, u.name, u.email, m.joinedAt) " +
           "FROM ProjectMember m JOIN m.user u " +
           "WHERE m.project.id = :projectId " +
           "ORDER BY m.joinedAt")
    List<MemberResponse> findMembersByProjectId(@Param("projectId") Long projectId);
}
