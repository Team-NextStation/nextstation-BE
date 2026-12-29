package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.command.PostHideCommandService;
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

@WebMvcTest(PostHideController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class PostHideControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PostHideCommandService service;
    @MockitoBean private JwtProvider jwtProvider;

    @Test
    void hideToday_usesAuthenticatedMember() throws Exception {
        authenticate();

        mockMvc.perform(put("/api/v1/posts/10/hide-today").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(service).hideToday(1L, 10L);
    }

    @Test
    void hideToday_missingToken() throws Exception {
        mockMvc.perform(put("/api/v1/posts/10/hide-today"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L})
    void hideToday_nonPositivePostId(long postId) throws Exception {
        authenticate();
        mockMvc.perform(put("/api/v1/posts/{postId}/hide-today", postId).header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()));
        verifyNoInteractions(service);
    }

    @Test
    void hideToday_notEvent() throws Exception {
        authenticate();
        willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND)).given(service).hideToday(1L, 10L);

        mockMvc.perform(put("/api/v1/posts/10/hide-today").header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    private void authenticate() {
        given(jwtProvider.parseClaims("token")).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }
}
