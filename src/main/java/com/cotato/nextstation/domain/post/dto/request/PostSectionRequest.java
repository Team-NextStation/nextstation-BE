package com.cotato.nextstation.domain.post.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "글 항목 (소제목 + 본문)")
public record PostSectionRequest(

        @Schema(description = "소제목. 선택값이며 없으면 null", example = "새 스탬프 3종을 모아 보세요")
        @Size(max = 100, message = "소제목은 100자를 넘을 수 없습니다.")
        String subtitle,

        // TEXT 컬럼 한도는 65,535바이트이므로 4바이트 문자만 입력해도 넘지 않는 길이로 제한한다.
        @Schema(description = "본문. 최대 10,000자", example = "새로 추가된 역을 여행하고 스탬프를 모아 보세요.")
        @NotBlank(message = "본문은 필수입니다.")
        @Size(max = 10000, message = "본문은 10,000자를 넘을 수 없습니다.")
        String content
) {
}
