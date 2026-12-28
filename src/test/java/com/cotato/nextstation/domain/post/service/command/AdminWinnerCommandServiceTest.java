package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminWinnerRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

@ExtendWith(MockitoExtension.class)
class AdminWinnerCommandServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long EVENT_ID = 10L;
    private static final LocalDateTime EVENT_START_AT = LocalDateTime.now().minusDays(5);
    private static final LocalDateTime EVENT_END_AT = LocalDateTime.now().minusDays(1);

    @InjectMocks
    private AdminWinnerCommandService adminWinnerCommandService;

    @Mock
    private AdminGuard adminGuard;

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostSectionCommandService postSectionCommandService;

    @Test
    @DisplayName("종료된 이벤트에 발표를 등록하면 글과 항목을 저장하고 글 ID를 반환한다")
    void createWinner_success() {
        // given
        Post event = endedEvent();
        Post winner = winner();
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.empty());
        given(postRepository.save(any(Post.class))).willReturn(winner);

        // when
        Long postId = adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()).postId();

        // then
        assertThat(postId).isEqualTo(20L);
        then(postSectionCommandService).should()
                .createSections(winner, List.of(new PostSectionRequest(null, "당첨을 축하드려요!")));
    }

    @Test
    @DisplayName("발표의 노출 대상은 이벤트의 노출 대상을 그대로 따른다")
    void createWinner_targetFollowsEvent() {
        // given
        Post event = Post.event(ADMIN_ID, "이벤트", "https://image.test/e.jpg",
                EVENT_START_AT, EVENT_END_AT, true, PostTarget.IOS, null, null, null);
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.empty());
        org.mockito.ArgumentCaptor<Post> captor = org.mockito.ArgumentCaptor.forClass(Post.class);
        given(postRepository.save(captor.capture())).willReturn(winner());

        // when
        adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request());

        // then
        assertThat(captor.getValue().getTarget()).isEqualTo(PostTarget.IOS);
    }

    @Test
    @DisplayName("게시 중인 이벤트에도 발표를 등록할 수 있다")
    void createWinner_publishedEvent_success() {
        // given
        LocalDateTime futureEndAt = LocalDateTime.now().plusDays(1);
        Post event = Post.event(ADMIN_ID, "이벤트", "https://image.test/e.jpg",
                EVENT_START_AT, futureEndAt, true, PostTarget.ALL, null, null, null);
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.empty());
        given(postRepository.save(any(Post.class))).willReturn(winner());
        AdminWinnerRequest request = new AdminWinnerRequest("당첨자 발표", "당첨을 축하드려요!", futureEndAt);

        // when & then — 종료되지 않았지만(게시 중) 예외 없이 등록된다
        assertThat(adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request).postId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("관리자가 아니면 등록, 수정, 삭제 모두 글에 접근하지 않고 거부된다")
    void notAdmin_forbidden() {
        // given
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN)).given(adminGuard).requireAdmin(ADMIN_ID);

        // when & then
        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminWinnerCommandService.updateWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminWinnerCommandService.deleteWinner(ADMIN_ID, EVENT_ID))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        then(postRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("게시 예정인 이벤트에는 발표를 등록할 수 없다")
    void createWinner_scheduledEvent_throws() {
        // given
        Post event = Post.event(ADMIN_ID, "이벤트", "https://image.test/e.jpg",
                LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(5), true, PostTarget.ALL, null, null, null);
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(event));

        // when & then
        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(PostErrorCode.WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT);
        then(postRepository).should(org.mockito.Mockito.never()).save(any(Post.class));
    }

    @Test
    @DisplayName("이미 발표가 등록된 이벤트에 다시 등록할 수 없다")
    void createWinner_alreadyExists_throws() {
        // given
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(endedEvent()));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.of(winner()));

        // when & then
        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(PostErrorCode.WINNER_ALREADY_EXISTS);
        then(postRepository).should(org.mockito.Mockito.never()).save(any(Post.class));
    }

    @Test
    @DisplayName("발표 일시가 이벤트 종료 일시보다 이르면 400을 반환한다")
    void createWinner_startAtBeforeEventEndAt_throws() {
        // given
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(endedEvent()));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.empty());
        AdminWinnerRequest request = new AdminWinnerRequest("당첨자 발표", "본문", EVENT_END_AT.minusMinutes(1));

        // when & then
        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request))
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_WINNER_PERIOD);
        then(postSectionCommandService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("존재하지 않거나 이벤트가 아닌 글에는 발표를 등록할 수 없다")
    void createWinner_eventNotFound_throws() {
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
    }

    @ParameterizedTest
    @EnumSource(value = PostType.class, names = "EVENT", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("이벤트가 아닌 글에는 발표를 등록할 수 없다")
    void createWinner_notEvent_throws(PostType type) {
        Post post = endedEvent();
        ReflectionTestUtils.setField(post, "type", type);
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(post));

        assertThatThrownBy(() -> adminWinnerCommandService.createWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
    }

    @Test
    @DisplayName("발표를 수정하면 제목, 본문, 발표 일시가 교체된다")
    void updateWinner_success() {
        // given
        Post event = endedEvent();
        Post winner = winner();
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.of(winner));
        AdminWinnerRequest request = new AdminWinnerRequest("수정된 발표", "수정된 본문", EVENT_END_AT.plusDays(1));

        // when
        adminWinnerCommandService.updateWinner(ADMIN_ID, EVENT_ID, request);

        // then
        assertThat(winner.getTitle()).isEqualTo("수정된 발표");
        assertThat(winner.getStartAt()).isEqualTo(request.startAt());
        then(postSectionCommandService).should()
                .replaceSections(winner, List.of(new PostSectionRequest(null, "수정된 본문")));
    }

    @Test
    @DisplayName("존재하지 않는 발표는 수정, 삭제할 수 없다")
    void winnerNotFound_throws() {
        given(postRepository.findByIdForUpdate(EVENT_ID)).willReturn(Optional.of(endedEvent()));
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminWinnerCommandService.updateWinner(ADMIN_ID, EVENT_ID, request()))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        assertThatThrownBy(() -> adminWinnerCommandService.deleteWinner(ADMIN_ID, EVENT_ID))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        then(postSectionCommandService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("발표를 삭제하면 항목을 먼저 지우고 글을 지운다")
    void deleteWinner_success() {
        // given
        Post winner = winner();
        given(postRepository.findByEventIdForUpdate(EVENT_ID)).willReturn(Optional.of(winner));

        // when
        adminWinnerCommandService.deleteWinner(ADMIN_ID, EVENT_ID);

        // then
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(postSectionCommandService, postRepository);
        order.verify(postSectionCommandService).deleteSections(winner);
        order.verify(postRepository).delete(winner);
    }

    private Post endedEvent() {
        Post event = Post.event(ADMIN_ID, "이벤트", "https://image.test/e.jpg",
                EVENT_START_AT, EVENT_END_AT, true, PostTarget.ALL, null, null, null);
        ReflectionTestUtils.setField(event, "id", EVENT_ID);
        return event;
    }

    private Post winner() {
        Post winner = Post.winner(ADMIN_ID, EVENT_ID, "당첨자 발표", EVENT_END_AT, EVENT_END_AT, PostTarget.ALL);
        ReflectionTestUtils.setField(winner, "id", 20L);
        return winner;
    }

    private AdminWinnerRequest request() {
        return new AdminWinnerRequest("당첨자 발표", "당첨을 축하드려요!", EVENT_END_AT);
    }
}
