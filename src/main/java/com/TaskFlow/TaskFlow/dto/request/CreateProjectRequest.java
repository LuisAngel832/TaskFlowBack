package com.TaskFlow.TaskFlow.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Solicitud para crear un nuevo proyecto")
public class CreateProjectRequest {
    
    @NotBlank(message = "El nombre del proyecto no puede estar vacío")
    @Size(max = 100, message = "El nombre del proyecto no puede superar los 100 caracteres")
    @Schema(description = "Nombre del proyecto", example = "Mi Proyecto")
    private String projectName;

    @NotBlank(message = "La descripción del proyecto no puede estar vacía")
    @Schema(description = "Descripción detallada del proyecto", example = "Este proyecto es para gestionar tareas del equipo")
    private String description;


}
