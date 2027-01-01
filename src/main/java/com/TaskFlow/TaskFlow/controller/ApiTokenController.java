package com.TaskFlow.TaskFlow.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.TaskFlow.TaskFlow.dto.request.CreateApiTokenRequest;
import com.TaskFlow.TaskFlow.dto.response.ApiTokenResponse;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.service.ApiTokenService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("api/v1/tokens")
@Tag(name = "Tokens personales", description = "Tokens con los que una IA entra en /mcp con los permisos del usuario")
public class ApiTokenController {

    private final ApiTokenService apiTokenService;

    public ApiTokenController(ApiTokenService apiTokenService) {
        this.apiTokenService = apiTokenService;
    }

    @Operation(summary = "Crear un token personal", description = "El token completo solo aparece en esta respuesta: después no se puede volver a ver.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Token creado exitosamente"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos")
    })
    @PostMapping
    public ResponseEntity<ApiTokenResponse> createToken(@Valid @RequestBody CreateApiTokenRequest request, @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(apiTokenService.createToken(request, user));
    }

    @Operation(summary = "Listar mis tokens", description = "Retorna los tokens del usuario autenticado, sin su valor.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Tokens obtenidos exitosamente")
    })
    @GetMapping
    public ResponseEntity<List<ApiTokenResponse>> getMyTokens(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(apiTokenService.getMyTokens(user.getId()));
    }

    @Operation(summary = "Revocar un token", description = "Borra el token, que deja de valer de inmediato.")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Token revocado exitosamente"),
        @ApiResponse(responseCode = "404", description = "Token no encontrado")
    })
    @DeleteMapping("/{tokenId}")
    public ResponseEntity<Void> revokeToken(@Parameter(description = "ID del token a revocar") @PathVariable Long tokenId, @AuthenticationPrincipal User user) {
        apiTokenService.revokeToken(tokenId, user.getId());
        return ResponseEntity.noContent().build();
    }
}
