package com.cotato.nextstation.domain.post.converter;

import com.cotato.nextstation.domain.post.dto.response.AdminPostCardResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.repository.PostRepository.AdminPostView;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class AdminPostConverter {

    public AdminPostDetailResponse toDetailResponse(Post post, List<PostSection> sections,
                                                    String authorNickname, LocalDateTime now) {
        return new AdminPostDetailResponse(
                post.getId(),
                post.getType(),
                post.getStatus(now),
                post.getTitle(),
                sections.stream()
                        .map(section -> new PostSectionResponse(section.getSubtitle(), section.getContent()))
                        .toList(),
                post.getTarget(),
                post.getStartAt(),
                post.getEndAt(),
                post.isPopup(),
                post.getImageUrl(),
                post.getActionType(),
                post.getActionLabel(),
                post.getActionUrl(),
                authorNickname
        );
    }

    public AdminPostListResponse toListResponse(List<AdminPostView> posts, LocalDateTime now,
                                                String nextCursor, boolean hasNext) {
        List<AdminPostCardResponse> cards = posts.stream()
                .map(post -> new AdminPostCardResponse(
                        post.getPostId(),
                        post.getType(),
                        PostStatus.of(post.getStartAt(), post.getEndAt(), now),
                        post.getTitle(),
                        post.getPreview(),
                        post.getImageUrl(),
                        post.getStartAt(),
                        post.getEndAt(),
                        post.getTarget(),
                        post.getAuthorNickname(),
                        post.getWinnerAnnounced()))
                .toList();
        return new AdminPostListResponse(cards, nextCursor, hasNext);
    }
}
