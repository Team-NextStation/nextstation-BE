package com.cotato.nextstation.domain.post.dto.response;

import com.cotato.nextstation.domain.post.enums.PostType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "사용자 소식 통합 목록")
public record UserPostListResponse(
        List<Item> posts,
        String nextCursor,
        boolean hasNext
) {
    public record Item(
            Long postId,
            PostType type,
            String title,
            LocalDateTime startAt,
            @Schema(description = "당첨자 발표인 경우 원래 이벤트 ID") Long eventId,
            @Schema(description = "당첨자 발표인 경우 원래 이벤트 제목") String eventTitle,
            @Schema(description = "읽음 여부 (가입 이전 소식 중 진행 중인 이벤트를 제외한 소식 및 게시 종료된 공지는 읽음으로 간주)") boolean isRead
    ) {}
}
