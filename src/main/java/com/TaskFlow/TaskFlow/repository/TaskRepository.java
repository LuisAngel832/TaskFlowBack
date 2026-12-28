package com.TaskFlow.TaskFlow.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    List<Task> findByProjectIdAndAssignedToId(Long projectId, Long userId);
}
