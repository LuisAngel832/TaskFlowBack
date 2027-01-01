package com.TaskFlow.TaskFlow.dto.response;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Respuesta con información de un token personal")
public class ApiTokenResponse {

    @Schema(description = "ID del token", example = "1")
    private Long id;

    @Schema(description = "Nombre del token", example = "Claude en mi portátil")
    private String name;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Token completo. Solo aparece al crearlo", example = "tfk_...")
    private String token;

    @Schema(description = "Fecha de creación", example = "2026-02-01T10:30:00")
    private LocalDateTime createdAt;

    @Schema(description = "Fecha en la que deja de valer", example = "2026-05-02T10:30:00")
    private LocalDateTime expiresAt;

    @Schema(description = "Último uso. Es null si no se ha usado", example = "2026-02-03T09:15:00")
    private LocalDateTime lastUsedAt;
}
