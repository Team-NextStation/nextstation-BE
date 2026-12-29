package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.PostPopupResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostUnreadResponse;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.query.PostPopupQueryService;
import com.cotato.nextstation.domain.post.service.query.UserPostQueryService;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.GlobalExceptionHandler;
import com.cotato.nextstation.global.jwt.JwtProvider;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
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

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserPostController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class UserPostControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private UserPostQueryService service;
    @MockitoBean private PostPopupQueryService postPopupQueryService;
    @MockitoBean private JwtProvider jwtProvider;

    @Test
    void getPopups_returnsList() throws Exception {
        authenticate();
        given(postPopupQueryService.getPopups(1L, PostPlatform.IOS)).willReturn(List.of(
                new PostPopupResponse(10L, PostType.NOTICE, "notice", List.of(), null, null, null, null)));

        mockMvc.perform(get("/api/v1/posts/popups").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].postId").value(10))
                .andExpect(jsonPath("$.data[0].type").value("NOTICE"));
    }

    @Test
    void getPopups_guestIsAllowedAndPassesNullMemberId() throws Exception {
        given(postPopupQueryService.getPopups(null, PostPlatform.IOS)).willReturn(List.of(
                new PostPopupResponse(10L, PostType.NOTICE, "notice", List.of(), null, null, null, null)));

        mockMvc.perform(get("/api/v1/posts/popups").param("platform", "IOS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].postId").value(10));
    }

    @Test
    void getPopups_invalidPlatform() throws Exception {
        authenticate();
        mockMvc.perform(get("/api/v1/posts/popups").param("platform", "ALL")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(postPopupQueryService);
    }

    @Test
    void returnsUnreadIndicatorForAuthenticatedMemberAndPlatform() throws Exception {
        authenticate();
        given(service.getUnread(1L, PostPlatform.IOS)).willReturn(new UserPostUnreadResponse(true));
        given(service.getUnread(1L, PostPlatform.ANDROID)).willReturn(new UserPostUnreadResponse(false));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasUnread").value(true));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "ANDROID")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasUnread").value(false));
    }

    @Test
    @DisplayName("비로그인 사용자는 미확인 소식 없음으로 응답하고 서비스를 호출하지 않는다")
    void unreadReturnsFalseForUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "IOS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasUnread").value(false));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "ANDROID")
                        .header("Authorization", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasUnread").value(false));
        verifyNoInteractions(service, jwtProvider);
    }

    @Test
    @DisplayName("유효하지 않은 토큰은 비로그인으로 간주하지 않고 401을 반환한다")
    void unreadRejectsInvalidToken() throws Exception {
        given(jwtProvider.parseClaims("invalid-token")).willThrow(new MalformedJwtException("malformed"));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "IOS")
                        .header("Authorization", "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.INVALID_TOKEN.getCode()));
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("만료된 토큰은 401을 반환한다")
    void unreadRejectsExpiredToken() throws Exception {
        given(jwtProvider.parseClaims("expired-token")).willThrow(new ExpiredJwtException(null, null, "expired"));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "IOS")
                        .header("Authorization", "Bearer expired-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(GlobalErrorCode.EXPIRED_TOKEN.getCode()));
        verifyNoInteractions(service);
    }

    @Test
    void unreadRejectsMissingOrInvalidPlatform() throws Exception {
        authenticate();
        mockMvc.perform(get("/api/v1/posts/unread").header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "ALL")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/unread"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "ALL"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void unreadReturnsNotFoundForMissingMember() throws Exception {
        authenticate();
        given(service.getUnread(1L, PostPlatform.WEB))
                .willThrow(new CustomException(MemberErrorCode.MEMBER_NOT_FOUND));
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "WEB")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(MemberErrorCode.MEMBER_NOT_FOUND.getCode()));
    }

    @Test
    void returnsListAndReadFlag() throws Exception {
        authenticate();
        given(service.getPosts(1L, PostPlatform.IOS, null, 5)).willReturn(
                new UserPostListResponse(List.of(new UserPostListResponse.Item(10L, PostType.NOTICE,
                        "notice", LocalDateTime.of(2026, 12, 1, 10, 0), null, null, false)), "next", true));
        mockMvc.perform(get("/api/v1/posts").param("platform", "IOS").param("size", "5")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.posts[0].postId").value(10))
                .andExpect(jsonPath("$.data.posts[0].isRead").value(false))
                .andExpect(jsonPath("$.data.nextCursor").value("next"))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    void returnsWinnerInOriginalEventDetail() throws Exception {
        authenticate();
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 10, 0);
        var winner = new UserPostDetailResponse.Winner(20L, "winner", start.plusDays(4), List.of(), false);
        given(service.getPost(1L, 20L, PostPlatform.IOS)).willReturn(new UserPostDetailResponse(10L,
                PostType.EVENT, "event", start, start.plusDays(3), PostStatus.ENDED, "image",
                List.of(), null, null, null, false, true, winner));
        mockMvc.perform(get("/api/v1/posts/20").param("platform", "IOS")
                        .header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.postId").value(10))
                .andExpect(jsonPath("$.data.winner.postId").value(20))
                .andExpect(jsonPath("$.data.winner.isRead").value(false))
                .andExpect(jsonPath("$.data.canParticipate").value(false));
    }

    @Test
    void rejectsMissingAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/posts").param("platform", "IOS"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/posts/20").param("platform", "IOS"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void rejectsInvalidPlatformAndId() throws Exception {
        authenticate();
        mockMvc.perform(get("/api/v1/posts").param("platform", "ALL").header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts").header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts/0").param("platform", "IOS").header("Authorization", "Bearer token"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void hiddenPostReturnsNotFound() throws Exception {
        authenticate();
        given(service.getPost(1L, 20L, PostPlatform.IOS)).willThrow(new CustomException(PostErrorCode.POST_NOT_FOUND));
        mockMvc.perform(get("/api/v1/posts/20").param("platform", "IOS").header("Authorization", "Bearer token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(PostErrorCode.POST_NOT_FOUND.getCode()));
    }

    private void authenticate() {
        given(jwtProvider.parseClaims("token")).willReturn(
                Jwts.claims().subject("1").add("purpose", "ACCESS").build());
    }
}
