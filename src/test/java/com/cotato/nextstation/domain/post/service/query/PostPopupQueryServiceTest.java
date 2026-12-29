package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.MemberStatus;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.dto.response.PostPopupResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.repository.EventHideRepository;
import com.cotato.nextstation.domain.post.repository.PostReadRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.exception.CustomException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PostPopupQueryServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private PostRepository postRepository;
    @Mock private PostSectionRepository postSectionRepository;
    @Mock private PostReadRepository postReadRepository;
    @Mock private EventHideRepository eventHideRepository;
    @InjectMocks private PostPopupQueryService service;

    @Test
    @DisplayName("읽지 않은 최신 공지와 숨기지 않은 최신 이벤트를 공지 먼저 순서로 반환한다")
    void returnsNoticeThenEvent() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        Post notice = post(PostType.NOTICE, 10L);
        Post event = post(PostType.EVENT, 20L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(notice));
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(event));
        given(postReadRepository.existsByMember_IdAndPost_Id(1L, 10L)).willReturn(false);
        given(eventHideRepository.isHiddenToday(1L, 20L)).willReturn(false);

        List<PostPopupResponse> result = service.getPopups(1L, PostPlatform.IOS);

        assertThat(result).extracting(PostPopupResponse::postId).containsExactly(10L, 20L);
    }

    @Test
    @DisplayName("이미 읽은 최신 공지는 그보다 오래된 공지로 대체하지 않고 아예 반환하지 않는다")
    void excludesReadNoticeWithoutFallingBackToOlderOne() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        Post notice = post(PostType.NOTICE, 10L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(notice));
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postReadRepository.existsByMember_IdAndPost_Id(1L, 10L)).willReturn(true);

        List<PostPopupResponse> result = service.getPopups(1L, PostPlatform.IOS);

        assertThat(result).isEmpty();
        verify(postRepository, times(1)).findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class));
    }

    @Test
    @DisplayName("둘 다 숨기지 않았으면 최신 이벤트 2건을 전부 최신순으로 반환한다")
    void returnsBothEventsWhenNeitherIsHiddenToday() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        Post newer = post(PostType.EVENT, 21L);
        Post older = post(PostType.EVENT, 20L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(newer, older));
        given(eventHideRepository.isHiddenToday(1L, 21L)).willReturn(false);
        given(eventHideRepository.isHiddenToday(1L, 20L)).willReturn(false);

        List<PostPopupResponse> result = service.getPopups(1L, PostPlatform.IOS);

        assertThat(result).extracting(PostPopupResponse::postId).containsExactly(21L, 20L);
    }

    @Test
    @DisplayName("최신 이벤트를 오늘 숨겨도, 동시에 진행 중인 다른 이벤트는 가려지지 않는다")
    void doesNotHideOtherEventWhenOnlyNewestIsHiddenToday() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        Post newer = post(PostType.EVENT, 21L);
        Post older = post(PostType.EVENT, 20L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(newer, older));
        given(eventHideRepository.isHiddenToday(1L, 21L)).willReturn(true);
        given(eventHideRepository.isHiddenToday(1L, 20L)).willReturn(false);

        List<PostPopupResponse> result = service.getPopups(1L, PostPlatform.IOS);

        assertThat(result).extracting(PostPopupResponse::postId).containsExactly(20L);
    }

    @Test
    @DisplayName("이벤트 후보 2건을 전부 오늘 숨기면 이벤트는 하나도 반환하지 않는다")
    void excludesAllEventsWhenBothHiddenToday() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        Post newer = post(PostType.EVENT, 21L);
        Post older = post(PostType.EVENT, 20L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(newer, older));
        given(eventHideRepository.isHiddenToday(1L, 21L)).willReturn(true);
        given(eventHideRepository.isHiddenToday(1L, 20L)).willReturn(true);

        assertThat(service.getPopups(1L, PostPlatform.IOS)).isEmpty();
    }

    @Test
    @DisplayName("공지는 최신 1건, 이벤트는 최신 2건까지만 조회한다")
    void noticeQueriesOnlyOne_eventQueriesTopTwo() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), eq(PageRequest.of(0, 1))))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), eq(PageRequest.of(0, 2))))
                .willReturn(List.of());

        service.getPopups(1L, PostPlatform.IOS);

        verify(postRepository).findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), eq(PageRequest.of(0, 1)));
        verify(postRepository).findPopupCandidates(eq(PostType.EVENT), any(), anyList(), eq(PageRequest.of(0, 2)));
    }

    @Test
    @DisplayName("후보가 없으면 빈 목록을 반환한다")
    void noCandidates() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(true);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());

        assertThat(service.getPopups(1L, PostPlatform.IOS)).isEmpty();
    }

    @Test
    @DisplayName("존재하지 않는 회원은 조회할 수 없다")
    void missingMember() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(false);

        assertThatThrownBy(() -> service.getPopups(1L, PostPlatform.IOS))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND));
    }

    @Test
    @DisplayName("탈퇴한 회원은 조회할 수 없다")
    void withdrawnMember() {
        given(memberRepository.existsByIdAndStatusNot(1L, MemberStatus.WITHDRAWN)).willReturn(false);

        assertThatThrownBy(() -> service.getPopups(1L, PostPlatform.IOS))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND));
        verifyNoInteractions(postRepository);
    }

    @Test
    @DisplayName("비로그인 사용자는 읽음·숨김 여부 상관없이 최신 후보를 그대로 받는다")
    void guestSkipsReadAndHideFilters() {
        Post notice = post(PostType.NOTICE, 10L);
        Post event = post(PostType.EVENT, 20L);
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(notice));
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of(event));

        List<PostPopupResponse> result = service.getPopups(null, PostPlatform.IOS);

        assertThat(result).extracting(PostPopupResponse::postId).containsExactly(10L, 20L);
    }

    @Test
    @DisplayName("비로그인 사용자는 회원 존재 여부를 확인하지 않는다")
    void guestSkipsMemberCheck() {
        given(postRepository.findPopupCandidates(eq(PostType.NOTICE), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());
        given(postRepository.findPopupCandidates(eq(PostType.EVENT), any(), anyList(), any(Pageable.class)))
                .willReturn(List.of());

        assertThat(service.getPopups(null, PostPlatform.IOS)).isEmpty();
        verifyNoInteractions(memberRepository, postReadRepository, eventHideRepository);
    }

    private Post post(PostType type, Long id) {
        Post post = Post.notice(99L, "title", LocalDateTime.now().minusDays(1), null, true, PostTarget.ALL);
        ReflectionTestUtils.setField(post, "type", type);
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }
}
