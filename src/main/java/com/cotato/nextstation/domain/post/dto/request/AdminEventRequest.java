package com.cotato.nextstation.domain.post.dto.request;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "관리자 이벤트 등록/수정 요청")
public record AdminEventRequest(

        @Schema(description = "이벤트 제목. 최대 100자", example = "새해 여행일지 추첨 이벤트")
        @NotBlank(message = "이벤트 제목은 필수입니다.")
        @Size(max = 100, message = "이벤트 제목은 100자를 넘을 수 없습니다.")
        String title,

        @Schema(description = "이벤트 이미지 URL. presigned URL 업로드 후 받은 값(folder=EVENT)을 그대로 넣는다")
        @NotBlank(message = "이벤트 이미지는 필수입니다.")
        @Size(max = 500, message = "이벤트 이미지 URL은 500자를 넘을 수 없습니다.")
        String imageUrl,

        @Schema(description = "이벤트 항목. 1개 이상이며 배열 순서가 노출 순서다")
        @NotEmpty(message = "본문이 있는 항목이 하나 이상 필요합니다.")
        List<@NotNull(message = "항목은 null일 수 없습니다.") @Valid PostSectionRequest> sections,

        @Schema(description = "참여 버튼 종류. 없으면 null", example = "EXTERNAL_LINK")
        ActionType actionType,

        @Schema(description = "참여 버튼 문구. actionType이 있으면 필수", example = "여행일지 작성하러 가기")
        @Size(max = 50, message = "참여 버튼 문구는 50자를 넘을 수 없습니다.")
        String actionLabel,

        @Schema(description = "외부 링크 주소. actionType이 EXTERNAL_LINK일 때만 필수", example = "https://example.com")
        @Size(max = 500, message = "외부 링크 주소는 500자를 넘을 수 없습니다.")
        String actionUrl,

        @Schema(description = "노출 대상", example = "ALL")
        @NotNull(message = "노출 대상은 필수입니다.")
        PostTarget target,

        @Schema(description = "게시 시작 일시. 현재보다 이전이면 바로 게시된다", example = "2027-01-05T10:00:00")
        @NotNull(message = "게시 시작 일시는 필수입니다.")
        LocalDateTime startAt,

        @Schema(description = "게시 종료 일시. 공지와 달리 이벤트는 필수다", example = "2027-01-31T23:59:00")
        @NotNull(message = "게시 종료 일시는 필수입니다.")
        LocalDateTime endAt,

        @Schema(description = "홈 팝업 노출 여부", example = "true")
        @NotNull(message = "홈 팝업 노출 여부는 필수입니다.")
        Boolean isPopup
) {
}
