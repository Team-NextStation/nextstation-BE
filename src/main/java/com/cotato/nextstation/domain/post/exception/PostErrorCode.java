package com.cotato.nextstation.domain.post.exception;

import com.cotato.nextstation.global.exception.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PostErrorCode implements ErrorCode {

    INVALID_POST_PERIOD(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_INVALID_POST_PERIOD", "게시 종료 일시는 시작 일시보다 늦어야 합니다."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "CLIENT_ERROR_404_POST_NOT_FOUND", "존재하지 않는 글입니다."),
    ;

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
