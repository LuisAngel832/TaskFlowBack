package com.TaskFlow.TaskFlow.mapper;

import org.springframework.stereotype.Component;
import com.TaskFlow.TaskFlow.entity.Task;
import com.TaskFlow.TaskFlow.entity.Project;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.entity.EnumPriorityTask;

import com.TaskFlow.TaskFlow.dto.request.CreateTaskRequest;
import com.TaskFlow.TaskFlow.dto.response.TaskResponse;

@Component
public class TaskMapper {
    
    public Task toEntity(CreateTaskRequest request, Project project) {
        Task task = new Task();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        if (request.getPriority() != null) {
            task.setPriority(EnumPriorityTask.valueOf(request.getPriority().toUpperCase()));
        }
        task.setDueDate(request.getDueDate());
        task.setProject(project);
        return task;
    }

    public TaskResponse toResponse(Task task) {
        User assignee = task.getAssignedTo();
        return new TaskResponse(
            task.getId(),
            task.getTitle(),
            task.getDescription(),
            task.getStatus().name(),
            task.getPriority().name(),
            task.getDueDate() != null ? task.getDueDate().toString() : null,
            task.getProject().getId(),
            assignee != null ? assignee.getId() : null,
            assignee != null ? assignee.getName() : null,
            assignee != null ? assignee.getEmail() : null
        );
    }
}
