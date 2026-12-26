package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// Spring Data가 메서드 이름으로 만들어내는 파생 쿼리는 실제 DB로 검증해야 컬럼/필드명 불일치를 잡을 수 있다.
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import(JpaAuditingConfig.class)
class PostRepositoryTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);
    private static final String IMAGE_URL = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/uuid.jpg";

    @Autowired
    private PostRepository postRepository;

    @Test
    @DisplayName("이미지 URL을 참조하는 글이 있으면 true를 반환한다")
    void existsByImageUrl() {
        postRepository.save(Post.event(1L, "이벤트", IMAGE_URL, START_AT, END_AT,
                true, PostTarget.ALL, null, null, null));

        assertThat(postRepository.existsByImageUrl(IMAGE_URL)).isTrue();
        assertThat(postRepository.existsByImageUrl(IMAGE_URL + "-other")).isFalse();
    }

    @Test
    @DisplayName("eventId를 참조하는 당첨자 발표가 있으면 true를 반환한다")
    void existsByEventId() {
        Post event = postRepository.save(Post.event(1L, "이벤트", IMAGE_URL, START_AT, END_AT,
                true, PostTarget.ALL, null, null, null));
        postRepository.save(Post.winner(1L, event.getId(), "당첨자 발표", END_AT, END_AT, PostTarget.ALL));

        assertThat(postRepository.existsByEventId(event.getId())).isTrue();
        assertThat(postRepository.existsByEventId(event.getId() + 999)).isFalse();
    }

    @Test
    @DisplayName("eventId로 당첨자 발표를 조회한다")
    void findByEventIdForUpdate() {
        Post event = postRepository.save(Post.event(1L, "이벤트", IMAGE_URL, START_AT, END_AT,
                true, PostTarget.ALL, null, null, null));
        Post winner = postRepository.save(Post.winner(1L, event.getId(), "당첨자 발표", END_AT, END_AT, PostTarget.ALL));

        assertThat(postRepository.findByEventIdForUpdate(event.getId()))
                .get().extracting(Post::getId).isEqualTo(winner.getId());
        assertThat(postRepository.findByEventIdForUpdate(event.getId() + 999)).isEmpty();
    }
}
