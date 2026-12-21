package com.cotato.nextstation.domain.post.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "관리자 글 등록 결과")
public record AdminPostCreateResponse(

        @Schema(description = "생성된 글 ID", example = "1")
        Long postId
) {
}
