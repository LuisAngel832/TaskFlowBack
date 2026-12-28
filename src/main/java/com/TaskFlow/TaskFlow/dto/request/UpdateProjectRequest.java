package com.TaskFlow.TaskFlow.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Solicitud para actualizar un proyecto existente")
public class UpdateProjectRequest {


    // Opcional: null conserva el nombre actual, pero no se admite vacío
    @Pattern(regexp = "(?s).*\\S.*", message = "El nombre del proyecto no puede estar vacío")
    @Size(max = 100, message = "El nombre del proyecto no puede superar los 100 caracteres")
    @Schema(description = "Nuevo nombre del proyecto (opcional)", example = "Proyecto Actualizado")
    private String projectName;

    @Schema(description = "Nueva descripción del proyecto (opcional)", example = "Descripción actualizada")
    private String description;
}
