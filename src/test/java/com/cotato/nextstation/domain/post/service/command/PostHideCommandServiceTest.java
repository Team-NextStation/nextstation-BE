package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.EventHideRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PostHideCommandServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private PostRepository postRepository;
    @Mock private EventHideRepository eventHideRepository;
    @InjectMocks private PostHideCommandService service;

    private Member member;

    @BeforeEach
    void setUp() {
        member = Member.builder().email("reader@example.com").password("password").build();
    }

    @Test
    @DisplayName("이벤트를 오늘 하루 숨김 처리한다")
    void hideToday() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        Post event = Post.event(99L, "event", null, LocalDateTime.now().minusDays(1), null,
                true, PostTarget.ALL, null, null, null);
        ReflectionTestUtils.setField(event, "id", 10L);
        given(postRepository.findById(10L)).willReturn(Optional.of(event));

        service.hideToday(1L, 10L);

        verify(eventHideRepository).hideFor24Hours(1L, 10L);
    }

    @Test
    @DisplayName("이벤트가 아닌 글은 숨김 처리할 수 없다")
    void notEvent() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        Post notice = Post.notice(99L, "notice", LocalDateTime.now().minusDays(1), null, true, PostTarget.ALL);
        ReflectionTestUtils.setField(notice, "id", 10L);
        given(postRepository.findById(10L)).willReturn(Optional.of(notice));

        assertThatThrownBy(() -> service.hideToday(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(eventHideRepository);
    }

    @Test
    @DisplayName("당첨자 발표 글은 숨김 처리할 수 없다")
    void winnerAnnouncement() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        Post winner = Post.notice(99L, "winner", LocalDateTime.now().minusDays(1), null, false, PostTarget.ALL);
        ReflectionTestUtils.setField(winner, "type", PostType.WINNER);
        ReflectionTestUtils.setField(winner, "id", 10L);
        given(postRepository.findById(10L)).willReturn(Optional.of(winner));

        assertThatThrownBy(() -> service.hideToday(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(eventHideRepository);
    }

    @Test
    @DisplayName("존재하지 않는 글은 숨김 처리할 수 없다")
    void missingPost() {
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(postRepository.findById(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.hideToday(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(eventHideRepository);
    }

    @Test
    @DisplayName("존재하지 않는 회원은 숨김 처리할 수 없다")
    void missingMember() {
        given(memberRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.hideToday(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND));
        verifyNoInteractions(postRepository, eventHideRepository);
    }

    @Test
    @DisplayName("탈퇴한 회원은 숨김 처리할 수 없다")
    void withdrawnMember() {
        member.withdraw();
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        assertThatThrownBy(() -> service.hideToday(1L, 10L))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND));
        verifyNoInteractions(postRepository, eventHideRepository);
    }
}
