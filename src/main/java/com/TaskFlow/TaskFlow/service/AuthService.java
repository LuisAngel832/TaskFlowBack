package com.TaskFlow.TaskFlow.service;

import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.TaskFlow.TaskFlow.dto.request.LoginRequest;
import com.TaskFlow.TaskFlow.dto.request.RegisterRequest;
import com.TaskFlow.TaskFlow.dto.response.AuthResponse;
import com.TaskFlow.TaskFlow.entity.Role;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.BadCredentialsException;
import com.TaskFlow.TaskFlow.exception.EmailAlreadyExistsException;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.security.AuthAttemptLimiter;
import com.TaskFlow.TaskFlow.security.JwtService;

import jakarta.transaction.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;

    private final AuthAttemptLimiter attemptLimiter;

    private final String unknownUserHash;

    public AuthService(UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthAttemptLimiter attemptLimiter) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.attemptLimiter = attemptLimiter;
        this.unknownUserHash = passwordEncoder.encode("unknown-user");
    }

    /**
     * POSIBLES MEJORAS:
     * - Enviar email de verificación
     * - Validar formato de email con regex
     * - Validar fortaleza de contraseña
     */
    @Transactional
    public AuthResponse registerUser(RegisterRequest registerRequest, String clientIp) {

        attemptLimiter.countRegistration(clientIp);

        if (userRepository.existsByEmail(registerRequest.getEmail())) {
            throw new EmailAlreadyExistsException("El correo electrónico ya está en uso");
        }

        User user = new User();
        user.setName(registerRequest.getName());
        user.setEmail(registerRequest.getEmail());

        user.setPasswordHash(passwordEncoder.encode(registerRequest.getPassword()));

        user.setRoles(Set.of(Role.USER));

        userRepository.save(user);

        return new AuthResponse(user.getId(), user.getName(), user.getEmail());
    }

    public AuthResponse loginUser(LoginRequest loginRequest, String clientIp) {

        attemptLimiter.countLogin(loginRequest.getEmail(), clientIp);

        User user = userRepository.findByEmail(loginRequest.getEmail()).orElse(null);

        // Se comprueba un hash aunque el correo no exista: si no, la respuesta rápida lo delataría
        String passwordHash = user != null ? user.getPasswordHash() : unknownUserHash;
        boolean passwordMatches = passwordEncoder.matches(loginRequest.getPassword(), passwordHash);

        if (user == null || !passwordMatches) {
            throw new BadCredentialsException("Credenciales inválidas");
        }

        attemptLimiter.loginSucceeded(loginRequest.getEmail(), clientIp);

        String token = jwtService.generateToken(user);

        return new AuthResponse(user.getId(), user.getName(), user.getEmail(), token);
    }
}
