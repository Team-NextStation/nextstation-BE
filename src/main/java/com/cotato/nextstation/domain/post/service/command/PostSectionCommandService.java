package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.IntStream;

/**
 * 글 항목의 저장·교체·삭제를 담당한다. 공지와 이벤트가 함께 사용한다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PostSectionCommandService {

    private final PostSectionRepository postSectionRepository;

    public void createSections(Post post, List<PostSectionRequest> sections) {
        postSectionRepository.saveAll(IntStream.range(0, sections.size())
                .mapToObj(order -> toEntity(post, sections.get(order), order))
                .toList());
    }

    // 다른 요청이 글을 먼저 삭제하면 항목을 저장할 수 없으므로 PostRepository.findByIdForUpdate로 글을 잠근 뒤 호출한다.
    public void replaceSections(Post post, List<PostSectionRequest> sections) {
        deleteSections(post);
        createSections(post, sections);
    }

    public void deleteSections(Post post) {
        postSectionRepository.deleteAllByPostId(post.getId());
    }

    private PostSection toEntity(Post post, PostSectionRequest section, int order) {
        return PostSection.builder()
                .post(post)
                .subtitle(StringUtils.hasText(section.subtitle()) ? section.subtitle() : null)
                .content(section.content())
                .displayOrder(order)
                .build();
    }
}
