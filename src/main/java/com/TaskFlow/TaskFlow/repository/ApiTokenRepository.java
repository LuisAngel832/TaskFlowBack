package com.TaskFlow.TaskFlow.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.TaskFlow.TaskFlow.entity.ApiToken;

public interface ApiTokenRepository extends JpaRepository<ApiToken, Long> {

    // Trae al usuario y sus roles, porque el filtro los necesita fuera de la sesión de base de datos
    @EntityGraph(attributePaths = "user.roles")
    Optional<ApiToken> findByTokenHash(String tokenHash);

    List<ApiToken> findByUserIdOrderByIdDesc(Long userId);

    Optional<ApiToken> findByIdAndUserId(Long id, Long userId);
}
