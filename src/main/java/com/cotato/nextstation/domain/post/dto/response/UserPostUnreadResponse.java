package com.cotato.nextstation.domain.post.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "홈 미확인 소식 존재 여부")
public record UserPostUnreadResponse(
        @Schema(description = "미확인 소식이 하나 이상 존재하는지 여부", example = "true")
        boolean hasUnread
) {}
