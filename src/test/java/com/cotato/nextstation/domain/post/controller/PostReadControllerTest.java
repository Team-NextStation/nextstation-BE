package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.command.PostReadCommandService;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.GlobalExceptionHandler;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.jwt.JwtProvider;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PostReadController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class PostReadControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PostReadCommandService service;
    @MockitoBean private JwtProvider jwtProvider;

    @Test
    void markAsRead_usesAuthenticatedMember() throws Exception {
        authenticate();

        mockMvc.perform(put("/api/v1/posts/10/read").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).markAsRead(1L, 10L, PostPlatform.IOS);
    }

    @Test
    void markAsRead_missingToken() throws Exception {
        mockMvc.perform(put("/api/v1/posts/10/read").param("platform", "IOS"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void markAsRead_invalidPlatform() throws Exception {
        authenticate();
        mockMvc.perform(put("/api/v1/posts/10/read").param("platform", "ALL")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void markAsRead_missingPlatform() throws Exception {
        authenticate();
        mockMvc.perform(put("/api/v1/posts/10/read").header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void markAsRead_hiddenPost() throws Exception {
        authenticate();
        willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND))
                .given(service).markAsRead(1L, 10L, PostPlatform.IOS);

        mockMvc.perform(put("/api/v1/posts/10/read").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    void markAsRead_nonPositivePostId(long postId) throws Exception {
        authenticate();
        mockMvc.perform(put("/api/v1/posts/{postId}/read", postId).param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()));
        verifyNoInteractions(service);
    }

    @Test
    void markAsRead_nonNumericPostId() throws Exception {
        authenticate();
        mockMvc.perform(put("/api/v1/posts/not-a-number/read").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.getCode()));
        verifyNoInteractions(service);
    }

    private void authenticate() {
        given(jwtProvider.parseClaims("token")).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }
}
