package com.cotato.nextstation.domain.post.exception;

import com.cotato.nextstation.global.exception.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum PostErrorCode implements ErrorCode {

    INVALID_POST_PERIOD(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_INVALID_POST_PERIOD", "게시 종료 일시는 시작 일시보다 늦어야 합니다."),
    ACTION_LABEL_REQUIRED(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_ACTION_LABEL_REQUIRED", "참여 버튼을 쓰려면 버튼 문구가 필요합니다."),
    ACTION_URL_REQUIRED(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_ACTION_URL_REQUIRED", "외부 링크 버튼은 링크 주소가 필요합니다."),
    INVALID_ACTION_FIELDS(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_INVALID_ACTION_FIELDS", "참여 버튼 종류와 맞지 않는 값이 포함되어 있습니다."),
    INVALID_WINNER_PERIOD(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_INVALID_WINNER_PERIOD", "발표 일시는 이벤트 게시 종료 일시보다 이르면 안 됩니다."),
    EVENT_END_AT_REQUIRED_FOR_WINNER(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_EVENT_END_AT_REQUIRED_FOR_WINNER", "게시 종료 일시가 없는 이벤트에는 당첨자 발표를 등록할 수 없습니다."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "CLIENT_ERROR_404_POST_NOT_FOUND", "존재하지 않는 글입니다."),
    WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT(HttpStatus.CONFLICT, "CLIENT_ERROR_409_WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT", "게시 예정인 이벤트에는 당첨자 발표를 등록할 수 없습니다."),
    WINNER_ALREADY_EXISTS(HttpStatus.CONFLICT, "CLIENT_ERROR_409_WINNER_ALREADY_EXISTS", "이미 당첨자 발표가 등록된 이벤트입니다."),
    EVENT_LOCKED_BY_WINNER(HttpStatus.CONFLICT, "CLIENT_ERROR_409_EVENT_LOCKED_BY_WINNER", "당첨자 발표가 등록된 이벤트는 수정할 수 없습니다."),
    ;

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
