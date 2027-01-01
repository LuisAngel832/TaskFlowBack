package com.TaskFlow.TaskFlow.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Solicitud para crear un token personal")
public class CreateApiTokenRequest {

    @NotBlank(message = "El nombre del token no puede estar vacío")
    @Size(max = 100, message = "El nombre del token no puede superar los 100 caracteres")
    @Schema(description = "Nombre para reconocer el token", example = "Claude en mi portátil")
    private String name;

    @Min(value = 1, message = "El token debe durar al menos 1 día")
    @Max(value = 365, message = "El token no puede durar más de 365 días")
    @Schema(description = "Días de validez; 90 si no se indica", example = "90")
    private Integer expiresInDays;
}
