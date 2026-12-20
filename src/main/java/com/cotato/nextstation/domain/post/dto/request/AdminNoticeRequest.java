package com.cotato.nextstation.domain.post.dto.request;

import com.cotato.nextstation.domain.post.enums.PostTarget;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "관리자 공지 등록/수정 요청")
public record AdminNoticeRequest(

        @Schema(description = "공지 제목. 최대 100자", example = "2027년 1월 업데이트")
        @NotBlank(message = "공지 제목은 필수입니다.")
        @Size(max = 100, message = "공지 제목은 100자를 넘을 수 없습니다.")
        String title,

        @Schema(description = "공지 항목. 1개 이상이며 배열 순서가 노출 순서다")
        @NotEmpty(message = "본문이 있는 항목이 하나 이상 필요합니다.")
        List<@NotNull(message = "항목은 null일 수 없습니다.") @Valid PostSectionRequest> sections,

        @Schema(description = "노출 대상", example = "ALL")
        @NotNull(message = "노출 대상은 필수입니다.")
        PostTarget target,

        @Schema(description = "게시 시작 일시. 현재보다 이전이면 바로 게시된다", example = "2027-01-05T10:00:00")
        @NotNull(message = "게시 시작 일시는 필수입니다.")
        LocalDateTime startAt,

        @Schema(description = "게시 종료 일시. 선택값이며 null이면 종료 없이 계속 게시된다", example = "2027-01-31T23:59:00")
        LocalDateTime endAt,

        @Schema(description = "홈 팝업 노출 여부", example = "true")
        @NotNull(message = "홈 팝업 노출 여부는 필수입니다.")
        Boolean isPopup
) {
}
