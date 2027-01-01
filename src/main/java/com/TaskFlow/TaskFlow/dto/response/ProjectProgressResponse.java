package com.TaskFlow.TaskFlow.dto.response;

/** Avance de un proyecto. overdue y unassigned no cuentan las tareas terminadas. */
public record ProjectProgressResponse(long total, long toDo, long inProgress, long done, long overdue, long unassigned) {
}
