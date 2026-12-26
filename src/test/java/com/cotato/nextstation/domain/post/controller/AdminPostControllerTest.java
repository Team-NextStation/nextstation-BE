package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.query.AdminPostQueryService;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.GlobalExceptionHandler;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.jwt.JwtProvider;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminPostController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AdminPostControllerTest {

    private static final String TOKEN = "access-token";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminPostQueryService adminPostQueryService;

    @MockitoBean
    private JwtProvider jwtProvider;

    @BeforeEach
    void authenticateAsMember1() {
        given(jwtProvider.parseClaims(TOKEN)).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }

    @Test
    @DisplayName("상세를 조회하면 200과 글 내용을 반환한다")
    void getPostDetail_success() throws Exception {
        given(adminPostQueryService.getPostDetail(1L, 10L)).willReturn(new AdminPostDetailResponse(
                10L, PostType.NOTICE, PostStatus.PUBLISHED, "1월 업데이트",
                List.of(new PostSectionResponse("소제목", "본문")), PostTarget.ALL,
                LocalDateTime.of(2027, 1, 5, 10, 0), null, true, null, null, null, null, "환승이"));

        mockMvc.perform(get("/api/v1/admin/posts/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(10))
                .andExpect(jsonPath("$.data.type").value("NOTICE"))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.sections[0].content").value("본문"))
                .andExpect(jsonPath("$.data.startAt").value("2027-01-05T10:00:00"))
                .andExpect(jsonPath("$.data.endAt").value(nullValue()))
                .andExpect(jsonPath("$.data.isPopup").value(true))
                .andExpect(jsonPath("$.data.authorNickname").value("환승이"));
    }

    @Test
    @DisplayName("글 ID가 양수가 아니면 400을 반환한다")
    void getPostDetail_notPositiveId() throws Exception {
        mockMvc.perform(get("/api/v1/admin/posts/0")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()));

        verifyNoInteractions(adminPostQueryService);
    }

    @Test
    @DisplayName("존재하지 않는 글이면 404를 반환한다")
    void getPostDetail_notFound() throws Exception {
        given(adminPostQueryService.getPostDetail(1L, 10L))
                .willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND));

        mockMvc.perform(get("/api/v1/admin/posts/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    @Test
    @DisplayName("관리자가 아니면 403을 반환한다")
    void getPostDetail_forbidden() throws Exception {
        given(adminPostQueryService.getPostDetail(1L, 10L))
                .willThrow(new CustomException(GlobalErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/admin/posts/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    @DisplayName("토큰이 없으면 401을 반환한다")
    void getPostDetail_withoutToken() throws Exception {
        mockMvc.perform(get("/api/v1/admin/posts/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.UNAUTHORIZED.getCode()));

        verifyNoInteractions(adminPostQueryService);
    }
}
