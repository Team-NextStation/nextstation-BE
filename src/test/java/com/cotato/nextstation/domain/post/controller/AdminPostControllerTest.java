package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.AdminPostCardResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostListResponse;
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
    @DisplayName("목록을 조회하면 200과 카드 목록, 다음 커서를 반환한다")
    void getPosts_success() throws Exception {
        given(adminPostQueryService.getPosts(1L, PostType.EVENT, PostStatus.PUBLISHED, "새해", "cursor-value", 20))
                .willReturn(new AdminPostListResponse(List.of(new AdminPostCardResponse(
                        10L, PostType.EVENT, PostStatus.PUBLISHED, "새해 이벤트", "새해를 맞아", "https://example.com/event.png",
                        LocalDateTime.of(2027, 1, 1, 0, 0), LocalDateTime.of(2027, 1, 31, 23, 59), PostTarget.ALL,
                        "환승이", false)), "next-cursor", true));

        mockMvc.perform(get("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .param("type", "EVENT")
                        .param("status", "PUBLISHED")
                        .param("keyword", "새해")
                        .param("cursor", "cursor-value")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.posts[0].postId").value(10))
                .andExpect(jsonPath("$.data.posts[0].status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.posts[0].preview").value("새해를 맞아"))
                .andExpect(jsonPath("$.data.posts[0].winnerAnnounced").value(false))
                .andExpect(jsonPath("$.data.nextCursor").value("next-cursor"))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    @DisplayName("글 종류가 없으면 400을 반환한다")
    void getPosts_missingType() throws Exception {
        mockMvc.perform(get("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.getCode()));

        verifyNoInteractions(adminPostQueryService);
    }

    @Test
    @DisplayName("존재하지 않는 게시 상태면 400을 반환한다")
    void getPosts_unknownStatus() throws Exception {
        mockMvc.perform(get("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .param("type", "NOTICE")
                        .param("status", "HIDDEN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_REQUEST.getCode()));

        verifyNoInteractions(adminPostQueryService);
    }

    @Test
    @DisplayName("페이지 크기가 50을 넘으면 400을 반환한다")
    void getPosts_sizeTooLarge() throws Exception {
        mockMvc.perform(get("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .param("type", "NOTICE")
                        .param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.VALIDATION_ERROR.getCode()));

        verifyNoInteractions(adminPostQueryService);
    }

    @Test
    @DisplayName("목록 조회도 관리자가 아니면 403을 반환한다")
    void getPosts_forbidden() throws Exception {
        given(adminPostQueryService.getPosts(1L, PostType.NOTICE, null, null, null, null))
                .willThrow(new CustomException(GlobalErrorCode.FORBIDDEN));

        mockMvc.perform(get("/api/v1/admin/posts")
                        .header("Authorization", "Bearer " + TOKEN)
                        .param("type", "NOTICE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    @DisplayName("상세를 조회하면 200과 글 내용을 반환한다")
    void getPostDetail_success() throws Exception {
        given(adminPostQueryService.getPostDetail(1L, 10L)).willReturn(new AdminPostDetailResponse(
                10L, PostType.NOTICE, PostStatus.PUBLISHED, "1월 업데이트",
                List.of(new PostSectionResponse("소제목", "본문")), PostTarget.ALL,
                LocalDateTime.of(2027, 1, 5, 10, 0), null, true, null, null, null, null, "환승이", null));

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
                .andExpect(jsonPath("$.data.authorNickname").value("환승이"))
                .andExpect(jsonPath("$.data.winner").value(nullValue()));
    }

    @Test
    @DisplayName("당첨자 발표가 등록된 이벤트면 발표 내용을 함께 반환한다")
    void getPostDetail_withWinner() throws Exception {
        given(adminPostQueryService.getPostDetail(1L, 10L)).willReturn(new AdminPostDetailResponse(
                10L, PostType.EVENT, PostStatus.ENDED, "추첨 이벤트",
                List.of(new PostSectionResponse(null, "본문")), PostTarget.ALL,
                LocalDateTime.of(2027, 1, 1, 9, 0), LocalDateTime.of(2027, 1, 14, 23, 59), false,
                "https://example.com/event.png", null, null, null, "환승이",
                new AdminPostDetailResponse.Winner("당첨자 발표", "당첨을 축하드려요!", LocalDateTime.of(2027, 1, 20, 10, 0))));

        mockMvc.perform(get("/api/v1/admin/posts/10")
                        .header("Authorization", "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.winner.title").value("당첨자 발표"))
                .andExpect(jsonPath("$.data.winner.content").value("당첨을 축하드려요!"))
                .andExpect(jsonPath("$.data.winner.startAt").value("2027-01-20T10:00:00"));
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
