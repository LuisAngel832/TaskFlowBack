package com.TaskFlow.TaskFlow.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.TaskFlow.TaskFlow.dto.request.CreateApiTokenRequest;
import com.TaskFlow.TaskFlow.dto.response.ApiTokenResponse;
import com.TaskFlow.TaskFlow.entity.ApiToken;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.repository.ApiTokenRepository;

@Service
public class ApiTokenService {

    /** Comienzo de todos los tokens: permite distinguirlos del token de la sesión. */
    public static final String PREFIX = "tfk_";

    private static final int DEFAULT_DAYS = 90;

    private final ApiTokenRepository apiTokenRepository;
    private final SecureRandom random = new SecureRandom();

    public ApiTokenService(ApiTokenRepository apiTokenRepository) {
        this.apiTokenRepository = apiTokenRepository;
    }

    @Transactional
    public ApiTokenResponse createToken(CreateApiTokenRequest request, User user) {
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        String token = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
        int days = request.getExpiresInDays() != null ? request.getExpiresInDays() : DEFAULT_DAYS;
        LocalDateTime now = LocalDateTime.now();

        ApiToken apiToken = new ApiToken();
        apiToken.setUser(user);
        apiToken.setName(request.getName());
        apiToken.setTokenHash(hash(token));
        apiToken.setCreatedAt(now);
        apiToken.setExpiresAt(now.plusDays(days));

        return toResponse(apiTokenRepository.save(apiToken), token);
    }

    public List<ApiTokenResponse> getMyTokens(Long userId) {
        return apiTokenRepository.findByUserIdOrderByIdDesc(userId).stream()
                .map(apiToken -> toResponse(apiToken, null))
                .toList();
    }

    @Transactional
    public void revokeToken(Long tokenId, Long userId) {
        ApiToken apiToken = apiTokenRepository.findByIdAndUserId(tokenId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Token no encontrado"));

        apiTokenRepository.delete(apiToken);
    }

    /** Devuelve al dueño del token si sigue vigente, y anota el uso. */
    @Transactional
    public Optional<User> authenticate(String token) {
        LocalDateTime now = LocalDateTime.now();

        return apiTokenRepository.findByTokenHash(hash(token))
                .filter(apiToken -> apiToken.getExpiresAt().isAfter(now))
                .map(apiToken -> {
                    apiToken.setLastUsedAt(now);
                    return apiToken.getUser();
                });
    }

    private ApiTokenResponse toResponse(ApiToken apiToken, String token) {
        return new ApiTokenResponse(
                apiToken.getId(),
                apiToken.getName(),
                token,
                apiToken.getCreatedAt(),
                apiToken.getExpiresAt(),
                apiToken.getLastUsedAt());
    }

    // El token ya es largo y aleatorio: basta una huella rápida, no hace falta BCrypt como en las contraseñas
    private static String hash(String token) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
