package com.cotato.nextstation.domain.station.dto.response;

import com.cotato.nextstation.domain.station.entity.LineCode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "노선별 뽑기 대상 역 목록." +
        "\"지금 뽑기 대상인 역 전체\"가 그대로 필요한 화면에서 쓴다. 보여줄 노선을 미리 정해두지 않으므로, " +
        "새 노선이 뽑기 대상으로 추가되면 이 응답에 자동으로 반영된다.")
public record DrawableStationsByLineResponse(

        @Schema(description = "노선 ID", example = "1")
        Long lineId,

        @Schema(description = "노선 코드. GET /api/v1/stations/lines의 code와 매칭해서 배지를 그린다", example = "LINE_1")
        LineCode lineCode,

        @Schema(description = "노선명", example = "1호선")
        String lineName,

        @Schema(description = "이 노선의 뽑기 대상 역 목록 (역명 가나다순)")
        List<StationItem> stations
) {
    @Schema(description = "뽑기 대상 역 항목")
    public record StationItem(

            @Schema(description = "역 ID. 그대로 stationId로 쓰면 된다", example = "123")
            Long stationId,

            @Schema(description = "역명", example = "보문역")
            String stationName
    ) {
    }
}
