package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.UserPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostUnreadResponse;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.service.query.UserPostQueryService;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.GlobalExceptionHandler;
import com.cotato.nextstation.global.jwt.JwtProvider;
import io.jsonwebtoken.Jwts;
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
    @MockitoBean private JwtProvider jwtProvider;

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
    void unreadRejectsUnauthenticatedRequests() throws Exception {
        mockMvc.perform(get("/api/v1/posts/unread").param("platform", "IOS"))
                .andExpect(status().isUnauthorized());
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
