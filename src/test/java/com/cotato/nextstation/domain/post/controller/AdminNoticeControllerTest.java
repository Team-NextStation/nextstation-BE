package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminNoticeRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.command.AdminNoticeCommandService;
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
import java.util.Collections;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminNoticeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminNoticeControllerTest {

    private static final String TOKEN = "access-token";
    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @MockitoBean
    private AdminNoticeCommandService adminNoticeCommandService;

    @MockitoBean
    private JwtProvider jwtProvider;

    @BeforeEach
    void authenticateAsMember1() {
        given(jwtProvider.parseClaims(TOKEN)).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }

    @Test
    @DisplayName("공지를 등록하면 200과 글 ID를 반환한다")
    void createNotice_success() throws Exception {
        AdminNoticeRequest request = request("1월 업데이트", List.of(new PostSectionRequest("소제목", "본문")));
        given(adminNoticeCommandService.createNotice(1L, request)).willReturn(new AdminPostCreateResponse(10L));

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(10));
    }

    @Test
    @DisplayName("제목이 공백이면 400을 반환한다")
    void createNotice_blankTitle() throws Exception {
        AdminNoticeRequest request = request(" ", List.of(new PostSectionRequest("소제목", "본문")));

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.title").value("공지 제목은 필수입니다."));
    }

    @Test
    @DisplayName("제목이 100자를 넘으면 400을 반환한다")
    void createNotice_titleTooLong() throws Exception {
        AdminNoticeRequest request = request("가".repeat(101), List.of(new PostSectionRequest("소제목", "본문")));

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.title").value("공지 제목은 100자를 넘을 수 없습니다."));
    }

    @Test
    @DisplayName("항목이 없으면 400을 반환한다")
    void createNotice_emptySections() throws Exception {
        AdminNoticeRequest request = request("1월 업데이트", List.of());

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.sections").exists());
    }

    @Test
    @DisplayName("항목이 null이면 400을 반환한다")
    void createNotice_nullSection() throws Exception {
        AdminNoticeRequest request = request("1월 업데이트", Collections.singletonList(null));

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons['sections[0]']").exists());
    }

    @Test
    @DisplayName("항목의 본문이 공백이면 400을 반환한다")
    void createNotice_blankContent() throws Exception {
        AdminNoticeRequest request = request("1월 업데이트", List.of(new PostSectionRequest("소제목", " ")));

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons['sections[0].content']").exists());
    }

    @Test
    @DisplayName("노출 대상, 시작 일시, 팝업 여부가 없으면 400을 반환한다")
    void createNotice_missingRequiredFields() throws Exception {
        AdminNoticeRequest request = new AdminNoticeRequest(
                "1월 업데이트", List.of(new PostSectionRequest("소제목", "본문")), null, null, null, null);

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.target").exists())
                .andExpect(jsonPath("$.reasons.startAt").exists())
                .andExpect(jsonPath("$.reasons.isPopup").exists());
    }

    @Test
    @DisplayName("존재하지 않는 노출 대상이면 400을 반환한다")
    void createNotice_unknownTarget() throws Exception {
        String requestBody = """
                {"title": "1월 업데이트", "sections": [{"content": "본문"}], "target": "PC",
                 "startAt": "2027-01-05T10:00:00", "isPopup": true}
                """;

        mockMvc.perform(post("/api/v1/admin/notices")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.getCode()));
    }

    @Test
    @DisplayName("공지를 수정하면 200을 반환한다")
    void updateNotice_success() throws Exception {
        AdminNoticeRequest request = request("1월 업데이트", List.of(new PostSectionRequest("소제목", "본문")));

        mockMvc.perform(put("/api/v1/admin/notices/10")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(adminNoticeCommandService).updateNotice(1L, 10L, request);
    }

    @Test
    @DisplayName("수정할 때도 요청 값을 검증해 400을 반환한다")
    void updateNotice_blankTitle() throws Exception {
        AdminNoticeRequest request = request(" ", List.of(new PostSectionRequest("소제목", "본문")));

        mockMvc.perform(put("/api/v1/admin/notices/10")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.title").exists());

        verifyNoInteractions(adminNoticeCommandService);
    }

    @Test
    @DisplayName("공지를 삭제하면 200을 반환한다")
    void deleteNotice_success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/notices/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(adminNoticeCommandService).deleteNotice(1L, 10L);
    }

    @Test
    @DisplayName("존재하지 않는 글이면 404를 반환한다")
    void deleteNotice_notFound() throws Exception {
        willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND))
                .given(adminNoticeCommandService).deleteNotice(1L, 10L);

        mockMvc.perform(delete("/api/v1/admin/notices/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("관리자가 아니면 403을 반환한다")
    void deleteNotice_forbidden() throws Exception {
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN))
                .given(adminNoticeCommandService).deleteNotice(1L, 10L);

        mockMvc.perform(delete("/api/v1/admin/notices/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    @DisplayName("토큰이 없으면 401을 반환한다")
    void deleteNotice_withoutToken() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/notices/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.getCode()));

        verifyNoInteractions(adminNoticeCommandService);
    }

    private AdminNoticeRequest request(String title, List<PostSectionRequest> sections) {
        return new AdminNoticeRequest(title, sections, PostTarget.ALL, START_AT, null, true);
    }
}
