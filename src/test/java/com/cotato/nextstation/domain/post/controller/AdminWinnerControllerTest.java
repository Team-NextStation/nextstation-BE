package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminWinnerRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.command.AdminWinnerCommandService;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.GlobalExceptionHandler;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.jwt.JwtProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminWinnerController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminWinnerControllerTest {

    private static final String TOKEN = "access-token";
    private static final Long EVENT_ID = 10L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @MockitoBean
    private AdminWinnerCommandService adminWinnerCommandService;

    @MockitoBean
    private JwtProvider jwtProvider;

    @BeforeEach
    void authenticateAsMember1() {
        given(jwtProvider.parseClaims(TOKEN)).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }

    @Test
    @DisplayName("발표를 등록하면 200과 글 ID를 반환한다")
    void createWinner_success() throws Exception {
        AdminWinnerRequest request = request("당첨자 발표", "당첨을 축하드려요!");
        given(adminWinnerCommandService.createWinner(1L, EVENT_ID, request)).willReturn(new AdminPostCreateResponse(20L));

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(20));
    }

    @Test
    @DisplayName("제목이 공백이면 400을 반환한다")
    void createWinner_blankTitle() throws Exception {
        AdminWinnerRequest request = request(" ", "본문");

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.title").value("발표 제목은 필수입니다."));
    }

    @Test
    @DisplayName("본문이 공백이면 400을 반환한다")
    void createWinner_blankContent() throws Exception {
        AdminWinnerRequest request = request("당첨자 발표", " ");

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.content").value("발표 본문은 필수입니다."));
    }

    @Test
    @DisplayName("발표 일시가 없으면 400을 반환한다")
    void createWinner_missingStartAt() throws Exception {
        String body = "{\"title\": \"당첨자 발표\", \"content\": \"본문\"}";

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.startAt").value("발표 일시는 필수입니다."));
    }

    @Test
    @DisplayName("게시 예정인 이벤트에 등록하면 409를 반환한다")
    void createWinner_scheduledEvent_conflict() throws Exception {
        AdminWinnerRequest request = request("당첨자 발표", "본문");
        willThrow(new CustomException(PostErrorCode.WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT))
                .given(adminWinnerCommandService).createWinner(1L, EVENT_ID, request);

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PostErrorCode.WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT.getCode()));
    }

    @Test
    @DisplayName("이미 발표가 등록된 이벤트면 409를 반환한다")
    void createWinner_alreadyExists_conflict() throws Exception {
        AdminWinnerRequest request = request("당첨자 발표", "본문");
        willThrow(new CustomException(PostErrorCode.WINNER_ALREADY_EXISTS))
                .given(adminWinnerCommandService).createWinner(1L, EVENT_ID, request);

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PostErrorCode.WINNER_ALREADY_EXISTS.getCode()));
    }

    @Test
    @DisplayName("존재하지 않는 이벤트면 404를 반환한다")
    void createWinner_eventNotFound() throws Exception {
        AdminWinnerRequest request = request("당첨자 발표", "본문");
        willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND))
                .given(adminWinnerCommandService).createWinner(1L, EVENT_ID, request);

        mockMvc.perform(post("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("발표를 수정하면 200을 반환한다")
    void updateWinner_success() throws Exception {
        AdminWinnerRequest request = request("수정된 발표", "수정된 본문");

        mockMvc.perform(put("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(adminWinnerCommandService).updateWinner(1L, EVENT_ID, request);
    }

    @Test
    @DisplayName("발표를 삭제하면 200을 반환한다")
    void deleteWinner_success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(adminWinnerCommandService).deleteWinner(1L, EVENT_ID);
    }

    @Test
    @DisplayName("관리자가 아니면 403을 반환한다")
    void deleteWinner_forbidden() throws Exception {
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN))
                .given(adminWinnerCommandService).deleteWinner(1L, EVENT_ID);

        mockMvc.perform(delete("/api/v1/admin/events/{eventId}/winner", EVENT_ID)
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    @DisplayName("토큰이 없으면 401을 반환한다")
    void deleteWinner_withoutToken() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/events/{eventId}/winner", EVENT_ID))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.getCode()));

        verifyNoInteractions(adminWinnerCommandService);
    }

    private AdminWinnerRequest request(String title, String content) {
        return new AdminWinnerRequest(title, content, START_AT);
    }
}
