package com.TaskFlow.TaskFlow.dto.request;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Solicitud para actualizar una tarea existente")
public class UpdateTaskRequest {

    // Opcional: null conserva el título actual, pero no se admite vacío
    @Pattern(regexp = "(?s).*\\S.*", message = "El título de la tarea no puede estar vacío")
    @Size(max = 100, message = "El título de la tarea no puede superar los 100 caracteres")
    @Schema(description = "Nuevo título de la tarea", example = "Título actualizado")
    private String title;

    @Schema(description = "Nueva descripción de la tarea", example = "Descripción actualizada")
    private String description;

    @Schema(description = "Nuevo estado de la tarea", example = "IN_PROGRESS", allowableValues = {"TO_DO", "IN_PROGRESS", "DONE"})
    private String status;

    @Schema(description = "Nueva prioridad de la tarea", example = "MEDIUM", allowableValues = {"LOW", "MEDIUM", "HIGH"})
    private String priority;

    // Con un espacio o con la T que se usa al crear
    @JsonFormat(pattern = "yyyy-MM-dd[ ]['T']HH:mm:ss")
    @Schema(description = "Nueva fecha de vencimiento", example = "2026-03-01 14:00:00")
    private LocalDateTime dueDate;
}
