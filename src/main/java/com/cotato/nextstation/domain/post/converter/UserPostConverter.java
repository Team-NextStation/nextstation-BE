package com.cotato.nextstation.domain.post.converter;

import com.cotato.nextstation.domain.post.dto.response.UserPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.repository.UserPostListView;
import com.cotato.nextstation.domain.post.service.query.PostReadPolicy;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class UserPostConverter {

    public UserPostListResponse.Item toListItem(UserPostListView post, LocalDateTime joinedAt,
                                               LocalDateTime now, Set<Long> reads) {
        return new UserPostListResponse.Item(post.getPostId(), post.getType(), post.getTitle(),
                post.getStartAt(), post.getEventId(), post.getEventTitle(),
                PostReadPolicy.isRead(post.getPostId(), post.getType(), post.getStartAt(), post.getEndAt(),
                        joinedAt, now, reads));
    }

    public UserPostDetailResponse toDetail(Post post, Post winner,
                                           Map<Long, List<PostSection>> sectionsByPost,
                                           LocalDateTime joinedAt, LocalDateTime now, Set<Long> reads) {
        PostStatus status = post.getStatus(now);
        UserPostDetailResponse.Winner winnerResponse = winner == null ? null :
                new UserPostDetailResponse.Winner(winner.getId(), winner.getTitle(), winner.getStartAt(),
                        sections(sectionsByPost, winner.getId()), isRead(winner, joinedAt, now, reads));
        return new UserPostDetailResponse(post.getId(), post.getType(), post.getTitle(),
                post.getStartAt(), post.getEndAt(), status, post.getImageUrl(), sections(sectionsByPost, post.getId()),
                post.getActionType(), post.getActionLabel(), post.getActionUrl(),
                post.getType() == PostType.EVENT && status == PostStatus.PUBLISHED && post.getActionType() != null,
                isRead(post, joinedAt, now, reads), winnerResponse);
    }

    private boolean isRead(Post post, LocalDateTime joinedAt, LocalDateTime now, Set<Long> reads) {
        return PostReadPolicy.isRead(post.getId(), post.getType(), post.getStartAt(), post.getEndAt(), joinedAt, now, reads);
    }

    private List<UserPostDetailResponse.Section> sections(Map<Long, List<PostSection>> sectionsByPost, Long postId) {
        return sectionsByPost.getOrDefault(postId, List.of()).stream()
                .map(s -> new UserPostDetailResponse.Section(s.getSubtitle(), s.getContent(), s.getDisplayOrder()))
                .toList();
    }
}
