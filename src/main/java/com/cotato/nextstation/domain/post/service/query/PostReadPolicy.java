package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.post.enums.PostType;

import java.time.LocalDateTime;
import java.util.Set;

// 화면의 읽음 상태를 계산하며 실제 읽음 기록을 생성하지 않는다.
public final class PostReadPolicy {

    private PostReadPolicy() {}

    public static boolean isRead(Long postId, PostType type, LocalDateTime startAt, LocalDateTime endAt,
                                 LocalDateTime joinedAt, LocalDateTime now, Set<Long> readPostIds) {
        return readPostIds.contains(postId) || startAt.isBefore(joinedAt)
                || (type == PostType.NOTICE && endAt != null && !now.isBefore(endAt));
    }
}
