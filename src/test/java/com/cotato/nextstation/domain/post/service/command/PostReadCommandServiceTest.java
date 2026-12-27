package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostRead;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostReadRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PostReadCommandServiceTest {

    @Mock private MemberRepository memberRepository;
    @Mock private PostRepository postRepository;
    @Mock private PostReadRepository postReadRepository;
    @InjectMocks private PostReadCommandService service;

    private Member member;

    @BeforeEach
    void setUp() {
        member = Member.builder().email("reader@example.com").password("password").build();
        given(memberRepository.findByIdForPostRead(1L)).willReturn(Optional.of(member));
    }

    @Test
    @DisplayName("종료된 공지도 최초 읽음 기록을 저장한다")
    void readEndedNotice() {
        Post post = notice(PostTarget.ALL, LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(1));
        given(postRepository.findByIdForRead(10L)).willReturn(Optional.of(post));

        service.markAsRead(1L, 10L, PostPlatform.IOS);

        ArgumentCaptor<PostRead> captor = ArgumentCaptor.forClass(PostRead.class);
        verify(postReadRepository).save(captor.capture());
        assertThat(captor.getValue().getMember()).isSameAs(member);
        assertThat(captor.getValue().getPost()).isSameAs(post);
        assertThat(captor.getValue().getReadAt()).isNotNull();
    }

    @Test
    @DisplayName("이미 읽은 소식의 최초 기록을 유지한다")
    void alreadyRead() {
        given(postRepository.findByIdForRead(10L)).willReturn(Optional.of(
                notice(PostTarget.IOS, LocalDateTime.now().minusDays(1), null)));
        given(postReadRepository.existsByMember_IdAndPost_Id(1L, 10L)).willReturn(true);

        service.markAsRead(1L, 10L, PostPlatform.IOS);

        verify(postReadRepository, never()).save(any());
    }

    @Test
    @DisplayName("게시 예정 소식은 읽음 처리할 수 없다")
    void scheduled() {
        given(postRepository.findByIdForRead(10L)).willReturn(Optional.of(
                notice(PostTarget.ALL, LocalDateTime.now().plusDays(1), null)));

        assertThatThrownBy(() -> service.markAsRead(1L, 10L, PostPlatform.IOS))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(postReadRepository);
    }

    @Test
    @DisplayName("다른 플랫폼 전용 소식은 읽음 처리할 수 없다")
    void differentPlatform() {
        given(postRepository.findByIdForRead(10L)).willReturn(Optional.of(
                notice(PostTarget.ANDROID, LocalDateTime.now().minusDays(1), null)));

        assertThatThrownBy(() -> service.markAsRead(1L, 10L, PostPlatform.IOS))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(postReadRepository);
    }

    @Test
    @DisplayName("존재하지 않는 소식은 읽음 처리할 수 없다")
    void missingPost() {
        given(postRepository.findByIdForRead(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsRead(1L, 10L, PostPlatform.WEB))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(PostErrorCode.POST_NOT_FOUND));
        verifyNoInteractions(postReadRepository);
    }

    @Test
    @DisplayName("탈퇴한 회원은 읽음 처리할 수 없다")
    void withdrawnMember() {
        member.withdraw();

        assertThatThrownBy(() -> service.markAsRead(1L, 10L, PostPlatform.WEB))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(MemberErrorCode.MEMBER_NOT_FOUND));
        verifyNoInteractions(postRepository, postReadRepository);
    }

    private Post notice(PostTarget target, LocalDateTime start, LocalDateTime end) {
        return Post.notice(99L, "notice", start, end, false, target);
    }
}
