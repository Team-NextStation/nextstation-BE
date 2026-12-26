package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminEventRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.command.AdminEventCommandService;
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

@WebMvcTest(AdminEventController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminEventControllerTest {

    private static final String TOKEN = "access-token";
    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);
    private static final String IMAGE_URL = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/uuid.jpg";

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @MockitoBean
    private AdminEventCommandService adminEventCommandService;

    @MockitoBean
    private JwtProvider jwtProvider;

    @BeforeEach
    void authenticateAsMember1() {
        given(jwtProvider.parseClaims(TOKEN)).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }

    @Test
    @DisplayName("이벤트를 등록하면 200과 글 ID를 반환한다")
    void createEvent_success() throws Exception {
        AdminEventRequest request = request("새해 추첨 이벤트");
        given(adminEventCommandService.createEvent(1L, request)).willReturn(new AdminPostCreateResponse(10L));

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(10));
    }

    @Test
    @DisplayName("제목이 공백이면 400을 반환한다")
    void createEvent_blankTitle() throws Exception {
        AdminEventRequest request = request(" ");

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.title").value("이벤트 제목은 필수입니다."));
    }

    @Test
    @DisplayName("이미지가 없으면 400을 반환한다")
    void createEvent_blankImageUrl() throws Exception {
        AdminEventRequest request = new AdminEventRequest(
                "새해 추첨 이벤트", " ", List.of(new PostSectionRequest("소제목", "본문")),
                null, null, null, PostTarget.ALL, START_AT, END_AT, true);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.imageUrl").value("이벤트 이미지는 필수입니다."));
    }

    @Test
    @DisplayName("이미지 URL이 500자를 넘으면 400을 반환한다")
    void createEvent_imageUrlTooLong() throws Exception {
        AdminEventRequest request = new AdminEventRequest(
                "새해 추첨 이벤트", "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/" + "a".repeat(450) + ".jpg",
                List.of(new PostSectionRequest("소제목", "본문")), null, null, null, PostTarget.ALL, START_AT, END_AT, true);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.imageUrl").value("이벤트 이미지 URL은 500자를 넘을 수 없습니다."));
    }

    @Test
    @DisplayName("참여 버튼 문구가 50자를 넘으면 400을 반환한다")
    void createEvent_actionLabelTooLong() throws Exception {
        AdminEventRequest request = request("새해 추첨 이벤트", ActionType.COURSE_BROWSE, "가".repeat(51), null);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.actionLabel").value("참여 버튼 문구는 50자를 넘을 수 없습니다."));
    }

    @Test
    @DisplayName("외부 링크 주소가 500자를 넘으면 400을 반환한다")
    void createEvent_actionUrlTooLong() throws Exception {
        AdminEventRequest request = request(
                "새해 추첨 이벤트", ActionType.EXTERNAL_LINK, "문구", "https://example.com/" + "a".repeat(490));

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.actionUrl").value("외부 링크 주소는 500자를 넘을 수 없습니다."));
    }

    @Test
    @DisplayName("항목이 없으면 400을 반환한다")
    void createEvent_emptySections() throws Exception {
        AdminEventRequest request = new AdminEventRequest(
                "새해 추첨 이벤트", IMAGE_URL, List.of(), null, null, null, PostTarget.ALL, START_AT, END_AT, true);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.sections").exists());
    }

    @Test
    @DisplayName("노출 대상, 시작 일시, 팝업 여부가 없으면 400을 반환한다")
    void createEvent_missingRequiredFields() throws Exception {
        AdminEventRequest request = new AdminEventRequest(
                "새해 추첨 이벤트", IMAGE_URL, List.of(new PostSectionRequest("소제목", "본문")),
                null, null, null, null, null, null, null);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.target").exists())
                .andExpect(jsonPath("$.reasons.startAt").exists())
                .andExpect(jsonPath("$.reasons.endAt").value("게시 종료 일시는 필수입니다."))
                .andExpect(jsonPath("$.reasons.isPopup").exists());
    }

    @Test
    @DisplayName("공지와 달리 게시 종료 일시가 없으면 400을 반환한다")
    void createEvent_missingEndAt() throws Exception {
        AdminEventRequest request = new AdminEventRequest(
                "새해 추첨 이벤트", IMAGE_URL, List.of(new PostSectionRequest("소제목", "본문")),
                null, null, null, PostTarget.ALL, START_AT, null, true);

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()))
                .andExpect(jsonPath("$.reasons.endAt").value("게시 종료 일시는 필수입니다."));
    }

    @Test
    @DisplayName("참여 버튼 값 조합이 잘못되면 400을 반환한다")
    void createEvent_invalidActionFields() throws Exception {
        willThrow(new CustomException(PostErrorCode.ACTION_URL_REQUIRED))
                .given(adminEventCommandService).createEvent(1L, request("새해 추첨 이벤트", ActionType.EXTERNAL_LINK, "문구", null));

        mockMvc.perform(post("/api/v1/admin/events")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request("새해 추첨 이벤트", ActionType.EXTERNAL_LINK, "문구", null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(PostErrorCode.ACTION_URL_REQUIRED.getCode()));
    }

    @Test
    @DisplayName("이벤트를 수정하면 200을 반환한다")
    void updateEvent_success() throws Exception {
        AdminEventRequest request = request("새해 추첨 이벤트");

        mockMvc.perform(put("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(adminEventCommandService).updateEvent(1L, 10L, request);
    }

    @Test
    @DisplayName("존재하지 않는 글이면 404를 반환한다")
    void updateEvent_notFound() throws Exception {
        AdminEventRequest request = request("새해 추첨 이벤트");
        willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND))
                .given(adminEventCommandService).updateEvent(1L, 10L, request);

        mockMvc.perform(put("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("당첨자 발표가 등록된 이벤트를 수정하면 409를 반환한다")
    void updateEvent_lockedByWinner_conflict() throws Exception {
        AdminEventRequest request = request("새해 추첨 이벤트");
        willThrow(new CustomException(PostErrorCode.EVENT_LOCKED_BY_WINNER))
                .given(adminEventCommandService).updateEvent(1L, 10L, request);

        mockMvc.perform(put("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PostErrorCode.EVENT_LOCKED_BY_WINNER.getCode()));
    }

    @Test
    @DisplayName("이벤트를 삭제하면 200을 반환한다")
    void deleteEvent_success() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(adminEventCommandService).deleteEvent(1L, 10L);
    }

    @Test
    @DisplayName("관리자가 아니면 403을 반환한다")
    void deleteEvent_forbidden() throws Exception {
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN))
                .given(adminEventCommandService).deleteEvent(1L, 10L);

        mockMvc.perform(delete("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    @DisplayName("당첨자 발표가 등록된 이벤트를 삭제하면 409를 반환한다")
    void deleteEvent_lockedByWinner_conflict() throws Exception {
        willThrow(new CustomException(PostErrorCode.EVENT_LOCKED_BY_WINNER))
                .given(adminEventCommandService).deleteEvent(1L, 10L);

        mockMvc.perform(delete("/api/v1/admin/events/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PostErrorCode.EVENT_LOCKED_BY_WINNER.getCode()));
    }

    @Test
    @DisplayName("토큰이 없으면 401을 반환한다")
    void deleteEvent_withoutToken() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/events/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.getCode()));

        verifyNoInteractions(adminEventCommandService);
    }

    private AdminEventRequest request(String title) {
        return request(title, null, null, null);
    }

    private AdminEventRequest request(String title, ActionType actionType, String actionLabel, String actionUrl) {
        return new AdminEventRequest(title, IMAGE_URL, List.of(new PostSectionRequest("소제목", "본문")),
                actionType, actionLabel, actionUrl, PostTarget.ALL, START_AT, END_AT, true);
    }
}
