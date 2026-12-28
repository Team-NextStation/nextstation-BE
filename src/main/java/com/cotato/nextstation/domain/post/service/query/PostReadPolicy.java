package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;

import java.time.LocalDateTime;
import java.util.Set;

// 화면의 읽음 상태를 계산하며 실제 읽음 기록을 생성하지 않는다.
public final class PostReadPolicy {

    private PostReadPolicy() {}

    public static boolean isRead(Long postId, PostType type, LocalDateTime startAt, LocalDateTime endAt,
                                 LocalDateTime joinedAt, LocalDateTime now, Set<Long> readPostIds) {
        // 가입 전 시작했더라도 현재 진행 중인 이벤트는 확인할 기회를 제공한다.
        boolean activeEvent = type == PostType.EVENT && PostStatus.of(startAt, endAt, now) == PostStatus.PUBLISHED;
        return readPostIds.contains(postId) || (startAt.isBefore(joinedAt) && !activeEvent)
                || (type == PostType.NOTICE && endAt != null && !now.isBefore(endAt));
    }
}
