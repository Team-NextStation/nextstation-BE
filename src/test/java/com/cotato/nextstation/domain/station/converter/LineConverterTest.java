package com.cotato.nextstation.domain.station.converter;

import com.cotato.nextstation.domain.station.dto.response.LineDetailResponse;
import com.cotato.nextstation.domain.station.dto.response.LineSummaryResponse;
import com.cotato.nextstation.domain.station.entity.Line;
import com.cotato.nextstation.domain.station.entity.LineCode;
import com.cotato.nextstation.domain.station.repository.StationLineRepository.StationLineView;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class LineConverterTest {

    private final LineConverter lineConverter = new LineConverter();

    private Line line(Long id, LineCode code) {
        Line line = Line.of(code);
        ReflectionTestUtils.setField(line, "id", id);
        return line;
    }

    private Line line(Long id, LineCode code, String iconImageUrl, String disabledStampImageUrl,
                       String badgeLabel, String darkColor, String lightColor) {
        Line line = line(id, code);
        ReflectionTestUtils.setField(line, "iconImageUrl", iconImageUrl);
        ReflectionTestUtils.setField(line, "disabledStampImageUrl", disabledStampImageUrl);
        ReflectionTestUtils.setField(line, "badgeLabel", badgeLabel);
        ReflectionTestUtils.setField(line, "darkColor", darkColor);
        ReflectionTestUtils.setField(line, "lightColor", lightColor);
        return line;
    }

    private StationLineView lineView(Long lineId, LineCode code) {
        StationLineView view = mock(StationLineView.class);
        given(view.getLineId()).willReturn(lineId);
        given(view.getLineName()).willReturn(code.getDisplayName());
        given(view.getLineCode()).willReturn(code);
        return view;
    }

    @Test
    @DisplayName("Line 엔티티의 id/name/code를 그대로 옮긴다")
    void toSummaryResponse_fromEntity() {
        // given
        Line line = line(6L, LineCode.LINE_6);

        // when
        LineSummaryResponse response = lineConverter.toSummaryResponse(line);

        // then
        assertThat(response.id()).isEqualTo(6L);
        assertThat(response.name()).isEqualTo("6호선");
        assertThat(response.code()).isEqualTo(LineCode.LINE_6);
    }

    @Test
    @DisplayName("역-호선 프로젝션의 lineId/lineName/lineCode를 그대로 옮긴다")
    void toSummaryResponse_fromProjection() {
        // given
        StationLineView view = lineView(18L, LineCode.UI_SINSEOL);

        // when
        LineSummaryResponse response = lineConverter.toSummaryResponse(view);

        // then
        assertThat(response.id()).isEqualTo(18L);
        assertThat(response.name()).isEqualTo("우이신설선");
        assertThat(response.code()).isEqualTo(LineCode.UI_SINSEOL);
    }

    @Test
    @DisplayName("여러 노선을 변환해도 입력 순서를 유지한다")
    void toSummaryResponses_keepsOrder() {
        // given: 노선 ID 순이 아닌 순서로 넣는다
        List<Line> lines = List.of(line(6L, LineCode.LINE_6), line(1L, LineCode.LINE_1));

        // when
        List<LineSummaryResponse> responses = lineConverter.toSummaryResponses(lines);

        // then
        assertThat(responses).extracting(LineSummaryResponse::name).containsExactly("6호선", "1호선");
    }

    @Test
    @DisplayName("빈 목록은 빈 목록으로 변환한다")
    void toSummaryResponses_empty() {
        // when
        List<LineSummaryResponse> responses = lineConverter.toSummaryResponses(List.of());

        // then
        assertThat(responses).isEmpty();
    }

    @Test
    @DisplayName("Line 엔티티의 배지/색상/이미지 필드를 모두 옮긴다")
    void toDetailResponse_fromEntity() {
        // given
        Line line = line(1L, LineCode.LINE_1, "icon-url", "disabled-url", "1", "#111111", "#eeeeee");

        // when
        LineDetailResponse response = lineConverter.toDetailResponse(line);

        // then
        assertThat(response).isEqualTo(
                new LineDetailResponse(1L, LineCode.LINE_1, "1호선", "1", "#111111", "#eeeeee", "icon-url", "disabled-url"));
    }

    @Test
    @DisplayName("배지/색상/이미지가 아직 준비되지 않은 노선은 해당 필드가 null로 변환된다")
    void toDetailResponse_withUnpreparedFields() {
        // given
        Line line = line(18L, LineCode.UI_SINSEOL, null, null, null, null, null);

        // when
        LineDetailResponse response = lineConverter.toDetailResponse(line);

        // then
        assertThat(response).isEqualTo(
                new LineDetailResponse(18L, LineCode.UI_SINSEOL, "우이신설선", null, null, null, null, null));
    }

    @Test
    @DisplayName("여러 노선을 변환해도 입력 순서를 유지한다")
    void toDetailResponses_keepsOrder() {
        // given: 노선 ID 순이 아닌 순서로 넣는다
        List<Line> lines = List.of(
                line(6L, LineCode.LINE_6, "icon-6", "disabled-6", "6", "#666666", "#fafafa"),
                line(1L, LineCode.LINE_1, "icon-1", "disabled-1", "1", "#111111", "#eeeeee"));

        // when
        List<LineDetailResponse> responses = lineConverter.toDetailResponses(lines);

        // then
        assertThat(responses).containsExactly(
                new LineDetailResponse(6L, LineCode.LINE_6, "6호선", "6", "#666666", "#fafafa", "icon-6", "disabled-6"),
                new LineDetailResponse(1L, LineCode.LINE_1, "1호선", "1", "#111111", "#eeeeee", "icon-1", "disabled-1"));
    }

    @Test
    @DisplayName("빈 목록은 빈 목록으로 변환한다")
    void toDetailResponses_empty() {
        // when
        List<LineDetailResponse> responses = lineConverter.toDetailResponses(List.of());

        // then
        assertThat(responses).isEmpty();
    }
}
