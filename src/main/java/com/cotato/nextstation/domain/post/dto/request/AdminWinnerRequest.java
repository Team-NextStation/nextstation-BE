package com.cotato.nextstation.domain.post.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "관리자 당첨자 발표 등록/수정 요청")
public record AdminWinnerRequest(

        @Schema(description = "발표 제목. 최대 100자", example = "당첨자 발표")
        @NotBlank(message = "발표 제목은 필수입니다.")
        @Size(max = 100, message = "발표 제목은 100자를 넘을 수 없습니다.")
        String title,

        @Schema(description = "발표 본문. 최대 10,000자", example = "당첨을 축하드려요! 여행토끼 · 환승고양이 · 겨울산책")
        @NotBlank(message = "발표 본문은 필수입니다.")
        @Size(max = 10000, message = "발표 본문은 10,000자를 넘을 수 없습니다.")
        String content,

        @Schema(description = "발표 일시. 현재보다 이전이면 바로 발표되고, 대상 이벤트의 게시 종료 일시보다 이르면 안 된다", example = "2027-01-05T10:00:00")
        @NotNull(message = "발표 일시는 필수입니다.")
        LocalDateTime startAt
) {
}
