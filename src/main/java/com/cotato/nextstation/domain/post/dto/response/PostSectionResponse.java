package com.cotato.nextstation.domain.post.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "글 항목 (소제목 + 본문)")
public record PostSectionResponse(

        @Schema(description = "소제목. 없으면 null", example = "새 스탬프 3종을 모아 보세요")
        String subtitle,

        @Schema(description = "본문", example = "새로 추가된 역을 여행하고 스탬프를 모아 보세요.")
        String content
) {
}
