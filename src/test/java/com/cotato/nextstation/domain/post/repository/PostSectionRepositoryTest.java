package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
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

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import(JpaAuditingConfig.class)
class PostSectionRepositoryTest {

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostSectionRepository postSectionRepository;

    @Test
    @DisplayName("해당 글의 항목만 노출 순서대로 조회한다")
    void findAllByPostIdOrderByDisplayOrderAsc() {
        // given
        Post post = savePost();
        Post otherPost = savePost();
        saveSection(post, "두 번째", 1);
        saveSection(post, "첫 번째", 0);
        saveSection(otherPost, "다른 글", 0);

        // when & then
        assertThat(postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(post.getId()))
                .extracting(PostSection::getContent)
                .containsExactly("첫 번째", "두 번째");
    }

    private Post savePost() {
        return postRepository.save(Post.notice(
                1L, "제목", LocalDateTime.of(2027, 1, 5, 10, 0), null, false, PostTarget.ALL));
    }

    private void saveSection(Post post, String content, int displayOrder) {
        postSectionRepository.save(PostSection.builder()
                .post(post).content(content).displayOrder(displayOrder)
                .build());
    }
}
