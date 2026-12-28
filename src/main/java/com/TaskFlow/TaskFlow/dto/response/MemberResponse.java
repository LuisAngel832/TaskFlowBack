package com.TaskFlow.TaskFlow.dto.response;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Miembro de un proyecto")
public class MemberResponse {

    @Schema(description = "ID del usuario", example = "5")
    private Long userId;

    @Schema(description = "Nombre del usuario", example = "Juan Pérez")
    private String name;

    @Schema(description = "Correo electrónico del usuario", example = "juan@example.com")
    private String email;

    @Schema(description = "Fecha en que se unió al proyecto. Es null si el propietario no tiene registro de miembro", example = "2026-01-19T10:30:00")
    private LocalDateTime joinedAt;
}
