package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// 항목 교체는 순서 유니크 제약과 SQL 실행 순서에 의존하므로 실제 DB로 검증한다.
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import({PostSectionCommandService.class, JpaAuditingConfig.class})
class PostSectionCommandServiceTest {

    @Autowired
    private PostSectionCommandService postSectionCommandService;
    @Autowired
    private PostRepository postRepository;
    @Autowired
    private PostSectionRepository postSectionRepository;

    private Post post;
    private Post otherPost;

    @BeforeEach
    void setUp() {
        post = savePost();
        otherPost = savePost();
        postSectionCommandService.createSections(otherPost, List.of(new PostSectionRequest(null, "다른 글 본문")));
    }

    @Test
    @DisplayName("항목은 요청 순서대로 저장되고 빈 소제목은 null로 저장된다")
    void createSections_savesInOrder() {
        postSectionCommandService.createSections(post, List.of(
                new PostSectionRequest("소제목", "첫 번째"), new PostSectionRequest(" ", "두 번째")));
        postSectionRepository.flush();

        assertThat(sectionsOf(post))
                .extracting(PostSection::getDisplayOrder, PostSection::getSubtitle, PostSection::getContent)
                .containsExactlyInAnyOrder(tuple(0, "소제목", "첫 번째"), tuple(1, null, "두 번째"));
    }

    @Test
    @DisplayName("항목을 교체하면 유니크 제약 위반 없이 기존 항목이 사라지고 다른 글의 항목은 유지된다")
    void replaceSections_replacesOnlyTargetPost() {
        postSectionCommandService.createSections(post, List.of(
                new PostSectionRequest(null, "기존 1"), new PostSectionRequest(null, "기존 2")));

        postSectionCommandService.replaceSections(post, List.of(new PostSectionRequest(null, "새 본문")));
        postSectionRepository.flush();

        assertThat(sectionsOf(post))
                .extracting(PostSection::getDisplayOrder, PostSection::getContent)
                .containsExactly(tuple(0, "새 본문"));
        assertThat(sectionsOf(otherPost)).hasSize(1);
    }

    private Post savePost() {
        return postRepository.save(Post.notice(
                1L, "제목", LocalDateTime.of(2027, 1, 5, 10, 0), null, false, PostTarget.ALL));
    }

    private List<PostSection> sectionsOf(Post target) {
        return postSectionRepository.findAll().stream()
                .filter(section -> section.getPost().getId().equals(target.getId()))
                .toList();
    }
}
