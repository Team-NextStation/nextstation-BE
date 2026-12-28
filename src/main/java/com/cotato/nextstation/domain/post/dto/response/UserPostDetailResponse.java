package com.cotato.nextstation.domain.post.dto.response;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "사용자 소식 상세 (당첨자 발표 선택 시 원래 이벤트 상세와 공개된 발표 반환)")
public record UserPostDetailResponse(
        Long postId,
        PostType type,
        String title,
        LocalDateTime startAt,
        LocalDateTime endAt,
        PostStatus status,
        String imageUrl,
        List<Section> sections,
        ActionType actionType,
        String actionLabel,
        String actionUrl,
        boolean canParticipate,
        @Schema(description = "읽음 여부 (가입 이전 소식 중 진행 중인 이벤트를 제외한 소식 및 게시 종료된 공지는 읽음으로 간주)") boolean isRead,
        @Schema(description = "공개된 당첨자 발표, 없거나 게시 예정이면 null") Winner winner
) {
    public record Section(String subtitle, String content, int displayOrder) {}

    public record Winner(Long postId, String title, LocalDateTime startAt, List<Section> sections, boolean isRead) {}
}
