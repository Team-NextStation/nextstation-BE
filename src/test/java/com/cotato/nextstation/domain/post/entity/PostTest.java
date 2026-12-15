package com.cotato.nextstation.domain.post.entity;

import com.cotato.nextstation.domain.post.enums.PostStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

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

    private Post post(LocalDateTime endAt) {
        Post post = new Post();
        ReflectionTestUtils.setField(post, "startAt", START_AT);
        ReflectionTestUtils.setField(post, "endAt", endAt);
        return post;
    }
}
