package com.cotato.nextstation.domain.station.converter;

import com.cotato.nextstation.domain.place.dto.response.PlaceInfoResponse;
import com.cotato.nextstation.domain.station.dto.response.DrawableStationsByLineResponse;
import com.cotato.nextstation.domain.station.dto.response.LineSummaryResponse;
import com.cotato.nextstation.domain.station.dto.response.StationPlaceCategoryResponse;
import com.cotato.nextstation.domain.station.dto.response.StationPlaceResponse;
import com.cotato.nextstation.domain.station.dto.response.StationPlacesResponse;
import com.cotato.nextstation.domain.station.dto.response.StationSummaryResponse;
import com.cotato.nextstation.domain.station.entity.Line;
import com.cotato.nextstation.domain.station.entity.Station;
import com.cotato.nextstation.domain.station.repository.StationRepository.DrawableStationView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class StationConverter {

    private final LineConverter lineConverter;

    public StationSummaryResponse toSummaryResponse(Station station, List<LineSummaryResponse> lines) {
        return new StationSummaryResponse(station.getId(), station.getStationName(), lines);
    }

    public StationPlacesResponse toPlacesResponse(Station station, List<LineSummaryResponse> lines, List<String> tags,
                                                  String defaultCourseName,
                                                  List<StationPlaceCategoryResponse> categories) {
        Line drawLine = station.getDrawLine();
        return new StationPlacesResponse(
                station.getId(),
                station.getStationName(),
                station.getDescription(),
                drawLine != null ? lineConverter.toSummaryResponse(drawLine) : null,
                lines,
                tags,
                defaultCourseName,
                categories
        );
    }

    public StationPlaceCategoryResponse toPlaceCategoryResponse(String categoryCode, String categoryName,
                                                                List<PlaceInfoResponse> places) {
        return new StationPlaceCategoryResponse(categoryCode, categoryName, places.stream()
                .map(this::toPlaceResponse)
                .toList());
    }

    // 쿼리가 이미 lineId, stationName 순으로 정렬해 내려주므로 LinkedHashMap으로 순서를 그대로 유지한다.
    public List<DrawableStationsByLineResponse> toDrawableStationsByLine(List<DrawableStationView> views) {
        Map<Long, List<DrawableStationView>> viewsByLineId = new LinkedHashMap<>();
        for (DrawableStationView view : views) {
            viewsByLineId.computeIfAbsent(view.getLineId(), id -> new ArrayList<>()).add(view);
        }

        List<DrawableStationsByLineResponse> result = new ArrayList<>();
        for (List<DrawableStationView> lineViews : viewsByLineId.values()) {
            DrawableStationView first = lineViews.get(0);
            List<DrawableStationsByLineResponse.StationItem> stations = lineViews.stream()
                    .map(view -> new DrawableStationsByLineResponse.StationItem(view.getStationId(), view.getStationName()))
                    .toList();
            result.add(new DrawableStationsByLineResponse(first.getLineId(), first.getLineCode(), first.getLineName(), stations));
        }
        return result;
    }

    private StationPlaceResponse toPlaceResponse(PlaceInfoResponse place) {
        return new StationPlaceResponse(
                place.placeId(),
                place.placeName(),
                place.description(),
                place.imageUrl(),
                place.xCoordinate(),
                place.yCoordinate()
        );
    }
}
