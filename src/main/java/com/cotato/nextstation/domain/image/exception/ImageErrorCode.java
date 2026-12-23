package com.cotato.nextstation.domain.image.exception;

import com.cotato.nextstation.global.exception.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ImageErrorCode implements ErrorCode {

    // 400
    INVALID_FILE_NAME(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_INVALID_FILE_NAME", "파일명에 확장자가 없습니다."),
    UNSUPPORTED_FILE_EXTENSION(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_UNSUPPORTED_FILE_EXTENSION", "지원하지 않는 이미지 확장자입니다. (jpg, jpeg, png, webp, gif만 허용)"),
    MISSING_MEMBER_ID(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_MISSING_MEMBER_ID", "memberId가 필요합니다."),
    MISSING_JOURNAL_ID(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_MISSING_JOURNAL_ID", "여행일지 이미지 업로드에는 journalId가 필요합니다."),
    MISSING_KAKAO_PLACE_ID(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_MISSING_KAKAO_PLACE_ID", "장소 사진 업로드에는 kakaoPlaceId가 필요합니다."),
    UNSUPPORTED_UPLOAD_FOLDER(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_UNSUPPORTED_UPLOAD_FOLDER", "presigned URL 발급 대상이 아닌 폴더입니다."),
    PROFILE_NOT_ALLOWED_IN_BATCH(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_400_PROFILE_NOT_ALLOWED_IN_BATCH", "프로필 이미지는 단일 업로드 API를 사용해주세요."),
    IMAGE_ACCESS_DENIED(HttpStatus.FORBIDDEN, "CLIENT_ERROR_403_IMAGE_ACCESS_DENIED", "본인의 이미지만 삭제할 수 있습니다."),
    JOURNAL_ACCESS_DENIED(HttpStatus.FORBIDDEN, "CLIENT_ERROR_403_JOURNAL_ACCESS_DENIED", "본인의 여행일지에만 이미지를 업로드할 수 있습니다."),
    INVALID_IMAGE_URL_FORMAT(HttpStatus.BAD_REQUEST, "CLIENT_ERROR_403_INVALID_IMAGE_URL_FORMAT", "잘못된 형식의 이미지 URL입니다."),
    PLACE_IMAGE_IN_USE(HttpStatus.CONFLICT, "CLIENT_ERROR_409_PLACE_IMAGE_IN_USE", "장소에 등록된 사진입니다. 장소 수정으로 사진을 먼저 뺀 뒤 삭제해주세요."),
    EVENT_IMAGE_IN_USE(HttpStatus.CONFLICT, "CLIENT_ERROR_409_EVENT_IMAGE_IN_USE", "게시 중인 이벤트의 사진입니다. 이벤트 수정으로 이미지를 먼저 교체한 뒤 삭제해주세요.")
            ;

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}