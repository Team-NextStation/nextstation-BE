package com.cotato.nextstation.domain.post.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "관리자 공지/이벤트 목록 조회 응답")
public record AdminPostListResponse(

        @Schema(description = "글 카드 목록. 게시 시작 일시 최신순")
        List<AdminPostCardResponse> posts,

        @Schema(description = "다음 페이지 커서. 마지막 페이지면 null", nullable = true)
        String nextCursor,

        @Schema(description = "다음 페이지 존재 여부", example = "true")
        boolean hasNext
) {
}
