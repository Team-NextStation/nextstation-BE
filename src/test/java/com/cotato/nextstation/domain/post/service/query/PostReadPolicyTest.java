package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.post.enums.PostType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PostReadPolicyTest {

    private static final Long POST_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 10, 10, 0);
    private static final LocalDateTime JOINED_AT = NOW.minusDays(2);
    private static final LocalDateTime BEFORE_SIGNUP = JOINED_AT.minusDays(1);

    @Test
    @DisplayName("가입 전 시작한 진행 중 이벤트는 미확인이고 실제 읽음 기록이 있으면 읽음이다")
    void activeEventBeforeSignupIsUnreadUntilRead() {
        assertThat(isRead(PostType.EVENT, BEFORE_SIGNUP, NOW.plusDays(1), Set.of())).isFalse();
        assertThat(isRead(PostType.EVENT, BEFORE_SIGNUP, NOW.plusDays(1), Set.of(POST_ID))).isTrue();
    }

    @Test
    @DisplayName("가입 전 시작한 이벤트는 종료 정각부터 읽음으로 간주한다")
    void preSignupEventBecomesReadAtExpiry() {
        assertThat(isRead(PostType.EVENT, BEFORE_SIGNUP, NOW.plusSeconds(1), Set.of())).isFalse();
        assertThat(isRead(PostType.EVENT, BEFORE_SIGNUP, NOW, Set.of())).isTrue();
        assertThat(isRead(PostType.EVENT, BEFORE_SIGNUP, NOW.minusDays(1), Set.of())).isTrue();
    }

    @Test
    @DisplayName("가입 전 공지와 당첨자 발표는 읽음으로 간주한다")
    void preSignupNoticeAndWinnerRemainRead() {
        assertThat(isRead(PostType.NOTICE, BEFORE_SIGNUP, null, Set.of())).isTrue();
        assertThat(isRead(PostType.WINNER, BEFORE_SIGNUP, null, Set.of())).isTrue();
    }

    @Test
    @DisplayName("가입 이후 게시된 종료 이벤트와 종료 공지는 기존 읽음 정책을 유지한다")
    void postsPublishedSinceSignupKeepExistingPolicy() {
        assertThat(isRead(PostType.EVENT, JOINED_AT, NOW, Set.of())).isFalse();
        assertThat(isRead(PostType.NOTICE, JOINED_AT, NOW, Set.of())).isTrue();
        assertThat(isRead(PostType.WINNER, JOINED_AT, null, Set.of())).isFalse();
    }

    private boolean isRead(PostType type, LocalDateTime startAt, LocalDateTime endAt, Set<Long> reads) {
        return PostReadPolicy.isRead(POST_ID, type, startAt, endAt, JOINED_AT, NOW, reads);
    }
}
