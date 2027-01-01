package com.TaskFlow.TaskFlow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.TaskFlow.TaskFlow.dto.request.CreateApiTokenRequest;
import com.TaskFlow.TaskFlow.dto.response.ApiTokenResponse;
import com.TaskFlow.TaskFlow.entity.ApiToken;
import com.TaskFlow.TaskFlow.entity.User;
import com.TaskFlow.TaskFlow.exception.ResourceNotFoundException;
import com.TaskFlow.TaskFlow.repository.ApiTokenRepository;

@ExtendWith(MockitoExtension.class)
class ApiTokenServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long TOKEN_ID = 7L;

    @Mock
    private ApiTokenRepository apiTokenRepository;

    private ApiTokenService apiTokenService;
    private User user;

    @BeforeEach
    void setUp() {
        apiTokenService = new ApiTokenService(apiTokenRepository);
        user = new User();
        user.setId(USER_ID);
    }

    @Test
    void storesOnlyAHashAndRecognizesTheTokenByIt() {
        ApiTokenResponse created = createToken(null);
        ApiToken stored = storedToken();
        when(apiTokenRepository.findByTokenHash(stored.getTokenHash())).thenReturn(Optional.of(stored));

        assertTrue(created.getToken().startsWith("tfk_"));
        assertNotEquals(created.getToken(), stored.getTokenHash());
        assertEquals(Optional.of(user), apiTokenService.authenticate(created.getToken()));
        assertNotNull(stored.getLastUsedAt());
    }

    @Test
    void lasts90DaysUnlessTheUserChooses() {
        createToken(null);
        ApiToken byDefault = storedToken();
        assertEquals(byDefault.getCreatedAt().plusDays(90), byDefault.getExpiresAt());
    }

    @Test
    void lastsTheChosenDays() {
        createToken(7);
        ApiToken chosen = storedToken();
        assertEquals(chosen.getCreatedAt().plusDays(7), chosen.getExpiresAt());
    }

    @Test
    void rejectsExpiredAndUnknownTokens() {
        ApiTokenResponse created = createToken(1);
        ApiToken stored = storedToken();
        stored.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(apiTokenRepository.findByTokenHash(any())).thenReturn(Optional.empty());
        when(apiTokenRepository.findByTokenHash(stored.getTokenHash())).thenReturn(Optional.of(stored));

        assertTrue(apiTokenService.authenticate(created.getToken()).isEmpty());
        assertTrue(apiTokenService.authenticate("tfk_inventado").isEmpty());
        assertNull(stored.getLastUsedAt());
    }

    @Test
    void theListNeverIncludesTheToken() {
        ApiToken stored = new ApiToken();
        stored.setName("Claude");
        when(apiTokenRepository.findByUserIdOrderByIdDesc(USER_ID)).thenReturn(List.of(stored));

        ApiTokenResponse listed = apiTokenService.getMyTokens(USER_ID).get(0);

        assertEquals("Claude", listed.getName());
        assertNull(listed.getToken());
    }

    @Test
    void someoneElsesTokenCannotBeRevoked() {
        when(apiTokenRepository.findByIdAndUserId(TOKEN_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> apiTokenService.revokeToken(TOKEN_ID, USER_ID));
        verify(apiTokenRepository, never()).delete(any());
    }

    private ApiTokenResponse createToken(Integer days) {
        when(apiTokenRepository.save(any())).thenAnswer(call -> call.getArgument(0));
        return apiTokenService.createToken(new CreateApiTokenRequest("Claude", days), user);
    }

    private ApiToken storedToken() {
        ArgumentCaptor<ApiToken> saved = ArgumentCaptor.forClass(ApiToken.class);
        verify(apiTokenRepository).save(saved.capture());
        return saved.getValue();
    }
}
