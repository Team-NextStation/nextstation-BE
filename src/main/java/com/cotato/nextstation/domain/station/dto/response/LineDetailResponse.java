package com.cotato.nextstation.domain.station.dto.response;

import com.cotato.nextstation.domain.station.entity.LineCode;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "노선 상세 정보. 프론트가 앱 시작 시 전체 노선을 한 번 받아 code 기준으로 캐싱해 쓰는 용도다.")
public record LineDetailResponse(

        @Schema(description = "노선 ID", example = "1")
        Long id,

        @Schema(description = "노선 코드. 다른 응답의 line.code와 매칭하는 키", example = "LINE_1")
        LineCode code,

        @Schema(description = "노선명", example = "1호선")
        String name,

        @Schema(description = "배지에 표시할 축약 이름. 1~9호선은 숫자, 그 외는 짧은 이름", nullable = true)
        String badgeLabel,

        @Schema(description = "노선 고유 색(진한 색). hex, 예: #7ba1ff", nullable = true)
        String darkColor,

        @Schema(description = "노선 고유 색(연한 색). hex, 예: #d7e7ff", nullable = true)
        String lightColor,

        @Schema(description = "노선 아이콘 이미지 URL. 아직 준비되지 않은 노선이면 null", nullable = true)
        String iconImageUrl,

        @Schema(description = "미획득 스탬프 이미지 URL. 아직 준비되지 않은 노선이면 null", nullable = true)
        String disabledStampImageUrl
) {
}
