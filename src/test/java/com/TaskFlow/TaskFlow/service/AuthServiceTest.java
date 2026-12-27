package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.security.JwtService;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String EMAIL = "user@example.com";

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void unknownEmailAndWrongPasswordGiveTheSameError() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user()));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        BadCredentialsException unknownEmail = assertThrows(BadCredentialsException.class,
                () -> authService.loginUser(login("unknown@example.com", "wrong")));
        BadCredentialsException wrongPassword = assertThrows(BadCredentialsException.class,
                () -> authService.loginUser(login(EMAIL, "wrong")));

        assertEquals(unknownEmail.getMessage(), wrongPassword.getMessage());
    }

    @Test
    void existingUserWithShortPasswordCanStillLogIn() {
        User user = user();
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("1", "hash")).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("token");

        assertEquals("token", authService.loginUser(login(EMAIL, "1")).getToken());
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
