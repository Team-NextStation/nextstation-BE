package com.cotato.nextstation.domain.post.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;

// 게시 상태. DB에 저장하지 않고 시작/종료 일시로 계산한다.
@Getter
@RequiredArgsConstructor
public enum PostStatus {

    SCHEDULED("게시 예정"),
    PUBLISHED("게시 중"),
    ENDED("게시 종료");

    private final String description;

    // 시작 시각 정각부터 게시 중, 종료 시각 정각부터 종료로 간주한다.
    // 목록 조회 쿼리의 상태 조건(PostRepository.findAdminPosts)도 같은 경계를 사용한다.
    public static PostStatus of(LocalDateTime startAt, LocalDateTime endAt, LocalDateTime now) {
        if (now.isBefore(startAt)) {
            return SCHEDULED;
        }
        if (endAt != null && !now.isBefore(endAt)) {
            return ENDED;
        }
        return PUBLISHED;
    }
}
