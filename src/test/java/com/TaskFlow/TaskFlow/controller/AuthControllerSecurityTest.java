package com.TaskFlow.TaskFlow.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.repository.UserRepository;
import com.TaskFlow.TaskFlow.security.CustomUserDetailsService;
import com.TaskFlow.TaskFlow.security.JwtAccessDeniedHandler;
import com.TaskFlow.TaskFlow.security.JwtAuthenticationEntryPoint;
import com.TaskFlow.TaskFlow.security.JwtService;
import com.TaskFlow.TaskFlow.security.SecurityConfig;
import com.TaskFlow.TaskFlow.service.ApiTokenService;
import com.TaskFlow.TaskFlow.service.AuthService;

@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, JwtService.class, CustomUserDetailsService.class,
        JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class })
@TestPropertySource(properties = {
        "taskflow.security.jwt.secret=c2VjcmV0by1zb2xvLXBhcmEtcHJ1ZWJhcy0wMTIzNDU2Nzg5",
        "taskflow.security.jwt.expiration-min=5",
        "spring.cors.allowed-origins=http://localhost:5173"
})
class AuthControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private ApiTokenService apiTokenService;
    @MockitoBean
    private UserRepository userRepository;
    // @EnableJpaAuditing está en la clase principal y lo necesita aunque aquí no haya JPA
    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @Test
    void currentUserWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void currentUserWithInvalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void currentUserWithValidTokenReturnsUser() throws Exception {
        User user = new User();
        user.setId(1L);
        user.setName("Usuario");
        user.setEmail("user@example.com");
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + jwtService.generateToken(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    void loginAndRegisterRemainPublic() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Usuario\",\"email\":\"user@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated());
    }
}
