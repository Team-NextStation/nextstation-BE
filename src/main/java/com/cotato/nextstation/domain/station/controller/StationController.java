package com.cotato.nextstation.domain.station.controller;

import com.cotato.nextstation.domain.place.enums.PlaceTagName;
import com.cotato.nextstation.domain.station.dto.response.DrawableStationsByLineResponse;
import com.cotato.nextstation.domain.station.dto.response.LineDetailResponse;
import com.cotato.nextstation.domain.station.dto.response.StationPlacesResponse;
import com.cotato.nextstation.domain.station.dto.response.StationSummaryResponse;
import com.cotato.nextstation.domain.station.service.query.StationQueryService;
import com.cotato.nextstation.global.common.response.CommonResponse;
import com.cotato.nextstation.global.validation.EnumNames;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/stations")
public class StationController {

    private final StationQueryService stationQueryService;

    @Operation(
            summary = "역 검색",
            description = """
                    역명으로 역을 검색한다.
                    - 검색 대상은 서울 내 전체 역
                    - **부분일치** 검색이다. 예를 들어 "십리"로 검색하면 왕십리역·답십리역·상왕십리역이 모두 나온다.
                    - 역명 끝의 "역"은 떼고 비교하므로 "왕십리"와 "왕십리역" 중 무엇을 입력해도 결과가 같다.
                    - 같은 이유로 **"역" 한 글자로 검색하면 이름 안쪽에 "역"이 든 역만** 나온다.
                      (역삼역·역촌역·동대문역사문화공원역·암사역사공원역) 모든 역명이 "역"으로 끝나므로
                      꼬리의 "역"은 검색 대상이 아니다.
                    - 정렬은 **완전일치 → 접두사일치 → 나머지 포함** 순이다.
                      ("서울역" 검색 시 서울역이 서울대입구역보다 위에 온다)
                    - 같은 순위 안에서는 **역명이 짧은 것부터**, 길이도 같으면 역명 오름차순이다.
                      ("서울" 검색 시 서울역 → 서울숲역 → 서울대입구역 → 서울대벤처타운역 순)
                    - 결과는 **최대 20개**까지만 반환한다.
                    - 환승역이면 소속 노선이 여러 개로 반환된다.
                    - 검색어가 비어 있거나 일치하는 역이 없으면 빈 목록을 반환한다(404가 아니다).
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "검색 성공 (결과 없으면 빈 목록)"),
    })
    @GetMapping
    public CommonResponse<List<StationSummaryResponse>> searchStations(
            @Parameter(description = "검색할 역명 (부분일치)", example = "십리")
            @RequestParam String keyword) {
        return CommonResponse.success(stationQueryService.searchByName(keyword));
    }

    @Operation(
            summary = "역별 장소 목록 조회",
            description = """
                    코스 만들기 화면에서 고를 수 있는 장소 후보를 카테고리별로 묶어 반환한다.
                    - 카테고리 노출 순서: 문화공간 → 식당 → 카페 → 산책포인트
                    - 카테고리당 최대 3개다. 후보가 더 많으면 잘라내고, 적으면 있는 만큼 내려준다.
                    - `travelStyles`를 안 보내면(랜덤뽑기 등) 호출할 때마다 같은 결과가 나오도록 id 순으로 고정한다.
                    - `travelStyles`를 보내면(맞춤추천 결과 화면) 카테고리 안에서 선택한 태그와 겹치는 개수가
                      많은 장소부터 우선 노출한다. 매칭 개수가 같은 장소끼리는 무작위로 섞인다.
                      (예: #가성비 #체험 2개가 겹치는 장소 → #가성비만 겹치는 장소 → 하나도 안 겹치는 장소 순)
                    - 장소가 없는 카테고리는 응답에서 빠진다.
                    - 뽑기 대상이 아닌 역은 장소가 없어 빈 목록으로 응답한다.
                    - `defaultCourseName`은 코스 저장 시 기본으로 채울 이름이며 사용자가 수정할 수 있다.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공 (장소가 없으면 빈 목록)"),
            @ApiResponse(responseCode = "400", description = "존재하지 않거나 중복된 여행 스타일 태그 (`GlobalErrorCode.VALIDATION_ERROR`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 역 (`StationErrorCode.STATION_NOT_FOUND`)"),
    })
    @GetMapping("/{stationId}/places")
    public CommonResponse<StationPlacesResponse> getStationPlaces(
            @Parameter(description = "역 ID", example = "6")
            @PathVariable Long stationId,
            @Parameter(description = "맞춤추천에서 고른 여행 스타일 태그(선택). 있으면 카테고리별 후보를 태그 매칭 우선으로 정렬한다.",
                    example = "NATURE,BUDGET,EXPERIENCE")
            @RequestParam(required = false)
            @EnumNames(value = PlaceTagName.class, message = "존재하지 않는 여행 스타일입니다.")
            List<String> travelStyles) {
        return CommonResponse.success(stationQueryService.getStationPlaces(stationId, travelStyles));
    }

    @Operation(
            summary = "전체 노선 목록 조회",
            description = """
                    서비스가 다루는 전체 노선을 id 오름차순으로 반환한다(현재는 데이터 생성 순서상 1~9호선 → 기타 노선이지만,
                    정렬이 보장된 규칙은 아니다). 코스가 등록돼 있는지와
                    무관하게 전체 노선이 내려가므로, 프론트는 앱 시작 시 이 응답을 한 번 받아
                    `code` 기준으로 캐싱해두고, 다른 API의 `line.code`와 매칭해서 배지 색·아이콘을 그리면 된다.
                    색상/아이콘이 아직 준비되지 않은 노선은 해당 필드가 null로 내려간다.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
    })
    @GetMapping("/lines")
    public CommonResponse<List<LineDetailResponse>> getLines() {
        return CommonResponse.success(stationQueryService.getAllLines());
    }

    @Operation(
            summary = "노선별 뽑기 대상 역 목록 조회",
            description = """
                    뽑기 대상 역 전체를 대표 노선별로 묶어 반환한다.
                    화면에 보여줄 노선/역을 서버가 미리 정해두지 않고 DB 상태 그대로가 필요한 화면에서 쓴다.
                    - 둘러보기 화면(`GET /api/v1/explore/*`)의 노선 칩/역 목록과는 다르다. "칩으로 보여줄
                      노선을 1~9호선으로 고정"하고 "공개 코스가 있는지"까지 함께 판단하는 화면 전용 응답이고,
                      여긴 그런 기준 없이 뽑기 대상 역을 있는 그대로 전부 내려준다.
                    - 새 노선이 뽑기 대상으로 추가되면 코드 변경 없이 이 응답에 자동으로 포함된다.
                    - 노선은 id 오름차순, 노선 안 역은 역명 가나다순이다.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
    })
    @GetMapping("/drawable")
    public CommonResponse<List<DrawableStationsByLineResponse>> getDrawableStations() {
        return CommonResponse.success(stationQueryService.getDrawableStationsByLine());
    }
}
