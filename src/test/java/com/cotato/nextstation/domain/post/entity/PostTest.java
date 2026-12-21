package com.cotato.nextstation.domain.post.entity;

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

    private void assertInvalidPeriod(ThrowingCallable callable) {
        assertThatThrownBy(callable)
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(PostErrorCode.INVALID_POST_PERIOD);
    }

    private Post notice(LocalDateTime endAt) {
        return Post.notice(1L, "제목", START_AT, endAt, true, PostTarget.ALL);
    }

    private Post post(LocalDateTime endAt) {
        Post post = new Post();
        ReflectionTestUtils.setField(post, "startAt", START_AT);
        ReflectionTestUtils.setField(post, "endAt", endAt);
        return post;
    }
}
