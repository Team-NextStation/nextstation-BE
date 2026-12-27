package com.cotato.nextstation.domain.post.entity;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.global.exception.CustomException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PostTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);

    @Test
    @DisplayName("시작 시각 전이면 게시 예정이다")
    void getStatus_beforeStart_scheduled() {
        assertThat(post(END_AT).getStatus(START_AT.minusNanos(1))).isEqualTo(PostStatus.SCHEDULED);
    }

    @Test
    @DisplayName("시작 시각 정각부터 종료 시각 직전까지 게시 중이다")
    void getStatus_betweenStartAndEnd_published() {
        Post post = post(END_AT);

        assertThat(post.getStatus(START_AT)).isEqualTo(PostStatus.PUBLISHED);
        assertThat(post.getStatus(END_AT.minusNanos(1))).isEqualTo(PostStatus.PUBLISHED);
    }

    @Test
    @DisplayName("종료 시각 정각부터 게시 종료다")
    void getStatus_atEnd_ended() {
        assertThat(post(END_AT).getStatus(END_AT)).isEqualTo(PostStatus.ENDED);
    }

    @Test
    @DisplayName("종료일이 없으면 시작 후 계속 게시 중이다")
    void getStatus_withoutEnd_published() {
        assertThat(post(null).getStatus(START_AT.plusYears(10))).isEqualTo(PostStatus.PUBLISHED);
    }

    @Test
    @DisplayName("공지는 종료일 없이 생성할 수 있다")
    void notice_withoutEnd_created() {
        Post notice = notice(null);

        assertThat(notice.getType()).isEqualTo(PostType.NOTICE);
        assertThat(notice.getAuthorId()).isEqualTo(1L);
        assertThat(notice.isPopup()).isTrue();
        assertThat(notice.getEndAt()).isNull();
    }

    @Test
    @DisplayName("공지 종료 일시가 시작 일시와 같거나 이르면 생성할 수 없다")
    void notice_endNotAfterStart_throws() {
        assertInvalidPeriod(() -> notice(START_AT));
        assertInvalidPeriod(() -> notice(START_AT.minusMinutes(1)));
    }

    @Test
    @DisplayName("공지 종료 일시가 시작 일시보다 늦지 않으면 수정할 수 없고 기존 값이 유지된다")
    void updateNotice_endNotAfterStart_throws() {
        Post notice = notice(END_AT);

        assertInvalidPeriod(() -> notice.updateNotice("새 제목", START_AT, START_AT, false, PostTarget.IOS));
        assertThat(notice.getTitle()).isEqualTo("제목");
    }

    @Test
    @DisplayName("이벤트는 참여 버튼 없이 생성할 수 있다")
    void event_withoutAction_created() {
        Post event = event(null, null, null);

        assertThat(event.getType()).isEqualTo(PostType.EVENT);
        assertThat(event.getImageUrl()).isEqualTo("https://image.test/event.jpg");
        assertThat(event.getActionType()).isNull();
    }

    @Test
    @DisplayName("참여 버튼 없음인데 버튼 문구나 외부 링크가 있으면 생성할 수 없다")
    void event_actionNull_withLabelOrUrl_throws() {
        assertThatThrownBy(() -> event(null, "문구", null))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_ACTION_FIELDS);
        assertThatThrownBy(() -> event(null, null, "https://example.com"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_ACTION_FIELDS);
    }

    @Test
    @DisplayName("앱 화면 이동 버튼은 버튼 문구 없이 생성할 수 없다")
    void event_appScreenAction_withoutLabel_throws() {
        assertThatThrownBy(() -> event(ActionType.COURSE_BROWSE, null, null))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.ACTION_LABEL_REQUIRED);
    }

    @Test
    @DisplayName("앱 화면 이동 버튼에 외부 링크가 있으면 생성할 수 없다")
    void event_appScreenAction_withUrl_throws() {
        assertThatThrownBy(() -> event(ActionType.JOURNAL_WRITE, "문구", "https://example.com"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_ACTION_FIELDS);
    }

    @Test
    @DisplayName("외부 링크 버튼은 버튼 문구와 링크가 모두 있어야 생성할 수 있다")
    void event_externalLinkAction_requiresLabelAndUrl() {
        assertThatThrownBy(() -> event(ActionType.EXTERNAL_LINK, null, "https://example.com"))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.ACTION_LABEL_REQUIRED);
        assertThatThrownBy(() -> event(ActionType.EXTERNAL_LINK, "문구", null))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.ACTION_URL_REQUIRED);

        Post event = event(ActionType.EXTERNAL_LINK, "문구", "https://example.com");
        assertThat(event.getActionLabel()).isEqualTo("문구");
        assertThat(event.getActionUrl()).isEqualTo("https://example.com");
    }

    @Test
    @DisplayName("이벤트 종료 일시가 시작 일시보다 늦지 않으면 수정할 수 없고 기존 값이 유지된다")
    void updateEvent_endNotAfterStart_throws() {
        Post event = event(null, null, null);

        assertThatThrownBy(() -> event.updateEvent("새 제목", "https://image.test/new.jpg", START_AT, START_AT,
                false, PostTarget.IOS, null, null, null))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_POST_PERIOD);
        assertThat(event.getTitle()).isEqualTo("제목");
    }

    @Test
    @DisplayName("당첨자 발표는 팝업 없음, 종료일 없음으로 고정 생성되고 노출 대상은 이벤트를 따른다")
    void winner_createdWithFixedFields() {
        Post winner = winner(END_AT, END_AT, PostTarget.IOS);

        assertThat(winner.getType()).isEqualTo(PostType.WINNER);
        assertThat(winner.getEventId()).isEqualTo(10L);
        assertThat(winner.getTarget()).isEqualTo(PostTarget.IOS);
        assertThat(winner.isPopup()).isFalse();
        assertThat(winner.getEndAt()).isNull();
    }

    @Test
    @DisplayName("발표 일시가 이벤트 종료 일시와 같으면 생성할 수 있다")
    void winner_startAtEqualsEventEndAt_created() {
        Post winner = winner(END_AT, END_AT);

        assertThat(winner.getStartAt()).isEqualTo(END_AT);
    }

    @Test
    @DisplayName("발표 일시가 이벤트 종료 일시보다 이르면 생성할 수 없다")
    void winner_startAtBeforeEventEndAt_throws() {
        assertThatThrownBy(() -> winner(END_AT.minusMinutes(1), END_AT))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_WINNER_PERIOD);
    }

    @Test
    @DisplayName("이벤트 종료 일시가 없으면(null) NPE 대신 전용 에러코드로 거부한다")
    void winner_eventEndAtNull_throwsEventEndAtRequired() {
        assertThatThrownBy(() -> winner(START_AT, null))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.EVENT_END_AT_REQUIRED_FOR_WINNER);
    }

    @Test
    @DisplayName("발표 일시가 이벤트 종료 일시보다 이르면 수정할 수 없고 기존 값이 유지된다")
    void updateWinner_startAtBeforeEventEndAt_throws() {
        Post winner = winner(END_AT, END_AT);

        assertThatThrownBy(() -> winner.updateWinner("새 제목", END_AT.minusMinutes(1), END_AT))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_WINNER_PERIOD);
        assertThat(winner.getTitle()).isEqualTo("당첨자 발표");
    }

    @Test
    @DisplayName("당첨자 발표를 수정하면 제목과 발표 일시가 바뀐다")
    void updateWinner_success() {
        Post winner = winner(END_AT, END_AT);

        winner.updateWinner("수정된 발표", END_AT.plusDays(1), END_AT);

        assertThat(winner.getTitle()).isEqualTo("수정된 발표");
        assertThat(winner.getStartAt()).isEqualTo(END_AT.plusDays(1));
        assertThat(winner.getEventId()).isEqualTo(10L);
    }

    private void assertInvalidPeriod(ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_POST_PERIOD);
    }

    private Post notice(LocalDateTime endAt) {
        return Post.notice(1L, "제목", START_AT, endAt, true, PostTarget.ALL);
    }

    private Post event(ActionType actionType, String actionLabel, String actionUrl) {
        return Post.event(1L, "제목", "https://image.test/event.jpg", START_AT, END_AT, true, PostTarget.ALL,
                actionType, actionLabel, actionUrl);
    }

    private Post post(LocalDateTime endAt) {
        Post post = new Post();
        ReflectionTestUtils.setField(post, "startAt", START_AT);
        ReflectionTestUtils.setField(post, "endAt", endAt);
        return post;
    }

    private Post winner(LocalDateTime startAt, LocalDateTime eventEndAt) {
        return winner(startAt, eventEndAt, PostTarget.ALL);
    }

    private Post winner(LocalDateTime startAt, LocalDateTime eventEndAt, PostTarget target) {
        return Post.winner(1L, 10L, "당첨자 발표", startAt, eventEndAt, target);
    }
}
