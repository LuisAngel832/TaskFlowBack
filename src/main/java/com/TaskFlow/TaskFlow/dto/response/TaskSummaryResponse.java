package com.TaskFlow.TaskFlow.dto.response;

import java.time.LocalDateTime;

import com.TaskFlow.TaskFlow.entity.EnumPriorityTask;
import com.TaskFlow.TaskFlow.entity.EnumTaskStatus;

/** Una tarea en una línea, para que una IA pueda leer muchas sin gastar de más. */
public record TaskSummaryResponse(Long id, String title, EnumTaskStatus status, EnumPriorityTask priority,
        LocalDateTime dueDate, String assigneeName) {
}
