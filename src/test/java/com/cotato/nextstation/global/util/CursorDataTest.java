package com.cotato.nextstation.global.util;

import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursorDataTest {

    @Test
    @DisplayName("인코딩한 커서를 디코딩하면 원래 값이 나온다")
    void encodeAndDecode() {
        CursorData cursorData = new CursorData(5L, null, LocalDateTime.of(2026, 12, 20, 10, 0));

        assertThat(CursorData.decode(cursorData.encode())).isEqualTo(cursorData);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    @DisplayName("커서가 비어 있으면 첫 페이지로 보고 null을 반환한다")
    void blankCursor(String cursor) {
        assertThat(CursorData.decode(cursor)).isNull();
    }

    // bnVsbA는 JSON "null"을 Base64URL로 인코딩한 값
    @ParameterizedTest
    @ValueSource(strings = {"bnVsbA", "abc", "!!!"})
    @DisplayName("JSON null이나 형식이 잘못된 커서는 INVALID_CURSOR")
    void invalidCursor(String cursor) {
        assertThatThrownBy(() -> CursorData.decode(cursor))
                .isInstanceOf(CustomException.class)
                .extracting("errorCode")
                .isEqualTo(GlobalErrorCode.INVALID_CURSOR);
    }
}
