package com.TaskFlow.TaskFlow.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.TaskFlow.TaskFlow.dto.response.ProjectProgressResponse;
import com.TaskFlow.TaskFlow.dto.response.TaskSummaryResponse;
import com.TaskFlow.TaskFlow.entity.EnumTaskStatus;
import com.TaskFlow.TaskFlow.entity.Task;

public interface TaskRepository extends JpaRepository<Task, Long> {
    
    @Query("SELECT t FROM Task t " +
           "JOIN t.project p " +
           "LEFT JOIN p.members m " +
           "WHERE t.assignedTo.id = :userId " +
           "OR p.owner.id = :userId " +
           "OR m.user.id = :userId")
    List<Task> findAllTasksForUser(@Param("userId") Long userId);

    // Trae a los usuarios asignados y sus roles en esta consulta; si no, habría otra por cada usuario
    @EntityGraph(attributePaths = "assignedTo.roles")
    @Query("SELECT t FROM Task t " +
           "JOIN t.project p " +
           "LEFT JOIN p.members m " +
           "WHERE p.id = :projectId " +
           "AND (p.owner.id = :userId " +
           "OR m.user.id = :userId)")
    List<Task> findAllTasksForUserByProject(@Param("userId") Long userId, @Param("projectId") Long projectId);

    @Query("SELECT new com.TaskFlow.TaskFlow.dto.response.TaskSummaryResponse(" +
           "t.id, t.title, t.status, t.priority, t.dueDate, a.name) " +
           "FROM Task t LEFT JOIN t.assignedTo a " +
           "WHERE t.project.id = :projectId " +
           "AND (:status IS NULL OR t.status = :status) " +
           "AND (:assigneeId IS NULL OR a.id = :assigneeId) " +
           "AND LOCATE(LOWER(:text), LOWER(t.title)) > 0 " +
           "ORDER BY t.id DESC")
    Slice<TaskSummaryResponse> search(@Param("projectId") Long projectId, @Param("status") EnumTaskStatus status,
            @Param("assigneeId") Long assigneeId, @Param("text") String text, Pageable pageable);

    // COUNT(CASE ...) cuenta solo las tareas que cumplen la condición
    @Query("SELECT new com.TaskFlow.TaskFlow.dto.response.ProjectProgressResponse(" +
           "COUNT(t), " +
           "COUNT(CASE WHEN t.status = TO_DO THEN 1 END), " +
           "COUNT(CASE WHEN t.status = IN_PROGRESS THEN 1 END), " +
           "COUNT(CASE WHEN t.status = DONE THEN 1 END), " +
           "COUNT(CASE WHEN t.status <> DONE AND t.dueDate < :now THEN 1 END), " +
           "COUNT(CASE WHEN t.status <> DONE AND t.assignedTo IS NULL THEN 1 END)) " +
           "FROM Task t WHERE t.project.id = :projectId")
    ProjectProgressResponse summarize(@Param("projectId") Long projectId, @Param("now") LocalDateTime now);

    List<Task> findByProjectIdAndAssignedToId(Long projectId, Long userId);
}
