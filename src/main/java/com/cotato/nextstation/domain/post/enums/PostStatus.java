package com.cotato.nextstation.domain.post.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 게시 상태. DB에 저장하지 않고 Post.getStatus(now)로 계산한다.
@Getter
@RequiredArgsConstructor
public enum PostStatus {

    SCHEDULED("게시 예정"),
    PUBLISHED("게시 중"),
    ENDED("게시 종료");

    private final String description;
}
