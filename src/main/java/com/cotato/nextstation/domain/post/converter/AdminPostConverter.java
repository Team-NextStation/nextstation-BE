package com.cotato.nextstation.domain.post.converter;

import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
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
}
