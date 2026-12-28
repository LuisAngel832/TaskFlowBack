package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.TaskFlow.TaskFlow.dto.request.LoginRequest;
import com.TaskFlow.TaskFlow.dto.request.RegisterRequest;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.BadCredentialsException;
import com.TaskFlow.TaskFlow.exception.EmailAlreadyExistsException;
import com.TaskFlow.TaskFlow.exception.TooManyAttemptsException;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.security.AuthAttemptLimiter;
import com.TaskFlow.TaskFlow.security.JwtService;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String EMAIL = "user@example.com";
    private static final String IP = "203.0.113.7";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn("unknown-user-hash");
        // 2 fallos por cuenta, 10 por IP y 1 registro por IP, cada 15 minutos
        authService = new AuthService(userRepository, passwordEncoder, jwtService,
                new AuthAttemptLimiter(2, 10, 1, 15));
    }

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameError() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));

        BadCredentialsException unknownEmail = assertThrows(BadCredentialsException.class,
                () -> authService.loginUser(login("unknown@example.com", "wrong"), IP));
        BadCredentialsException wrongPassword = assertThrows(BadCredentialsException.class,
                () -> authService.loginUser(login(EMAIL, "wrong"), IP));

        assertEquals(unknownEmail.getMessage(), wrongPassword.getMessage());
        // En ambos casos se comprueba un hash, para que tarden lo mismo
        verify(passwordEncoder).matches("wrong", "unknown-user-hash");
        verify(passwordEncoder).matches("wrong", "hash");
    }

    @Test
    void blockedAccountRejectsEvenTheCorrectPassword() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        for (int i = 0; i < 2; i++) {
            assertThrows(BadCredentialsException.class, () -> authService.loginUser(login(EMAIL, "wrong"), IP));
        }

        assertThrows(TooManyAttemptsException.class, () -> authService.loginUser(login(EMAIL, "correct"), IP));
        verify(passwordEncoder, never()).matches("correct", "hash");
    }

    @Test
    void successfulLoginResetsTheFailures() {
        User user = user();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(anyString(), anyString()))
                .thenAnswer(call -> "correct".equals(call.getArgument(0)));

        for (int i = 0; i < 3; i++) {
            assertThrows(BadCredentialsException.class, () -> authService.loginUser(login(EMAIL, "wrong"), IP));
            assertEquals(user.getId(), authService.loginUser(login(EMAIL, "correct"), IP).getId());
        }
    }

    @Test
    void existingUserWithShortPasswordCanStillLogIn() {
        User user = user();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("1", "hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("token");

        assertEquals("token", authService.loginUser(login(EMAIL, "1"), IP).getToken());
    }

    @Test
    void registrationsWithATakenEmailAlsoCountTowardsTheLimit() {
        RegisterRequest request = new RegisterRequest("Usuario", EMAIL, "password123");
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThrows(EmailAlreadyExistsException.class, () -> authService.registerUser(request, IP));
        assertThrows(TooManyAttemptsException.class, () -> authService.registerUser(request, IP));
    }

    @Test
    void registrationRequiresPasswordBetween8And72Characters() {
        assertFalse(isValidPassword("a".repeat(7)));
        assertTrue(isValidPassword("a".repeat(8)));
        assertTrue(isValidPassword("a".repeat(72)));
        assertFalse(isValidPassword("a".repeat(73)));
    }

    private static boolean isValidPassword(String password) {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(new RegisterRequest("Usuario", EMAIL, password)).isEmpty();
        }
    }

    private static LoginRequest login(String email, String password) {
        LoginRequest request = new LoginRequest();
        request.setEmail(email);
        request.setPassword(password);
        return request;
    }

    private static User user() {
        User user = new User();
        user.setId(1L);
        user.setName("Usuario");
        user.setEmail(EMAIL);
        user.setPasswordHash("hash");
        return user;
    }
}
