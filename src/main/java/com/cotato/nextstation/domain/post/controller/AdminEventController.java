package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminEventRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.service.command.AdminEventCommandService;
import com.cotato.nextstation.global.common.response.CommonResponse;
import com.cotato.nextstation.global.security.AuthenticationPrincipal;
import com.cotato.nextstation.global.security.JwtPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Event")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/admin/events")
public class AdminEventController {

    private final AdminEventCommandService adminEventCommandService;

    @Operation(
            summary = "관리자 이벤트 등록",
            description = """
                    이벤트를 등록한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - `imageUrl`은 presigned URL 업로드(folder=EVENT)를 마친 뒤 받은 값을 그대로 넣는다.
                    - `sections`는 1개 이상이며 배열 순서가 노출 순서다. 본문이 없는 항목은 400이므로 빈 항목은 빼고 보낸다.
                    - `actionType`이 없으면(null) 참여 버튼이 없는 이벤트다.
                    - `actionType`이 `EXTERNAL_LINK`면 `actionLabel`·`actionUrl` 모두 필수이고, 그 외(앱 화면 이동)는 `actionLabel`만 필수다.
                    - `startAt`이 현재보다 이전이면 바로 게시되고, 이후면 게시 예정이 된다.
                    - 공지와 달리 `endAt`은 필수다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "등록 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`, `GlobalErrorCode.INVALID_REQUEST`), 종료 일시가 시작 일시보다 늦지 않음 (`PostErrorCode.INVALID_POST_PERIOD`), 또는 참여 버튼 값 조합이 잘못됨 (`PostErrorCode.ACTION_LABEL_REQUIRED`, `PostErrorCode.ACTION_URL_REQUIRED`, `PostErrorCode.INVALID_ACTION_FIELDS`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
    })
    @PostMapping
    public CommonResponse<AdminPostCreateResponse> createEvent(
            @Valid @RequestBody AdminEventRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        return CommonResponse.success(adminEventCommandService.createEvent(principal.memberId(), request));
    }

    @Operation(
            summary = "관리자 이벤트 수정",
            description = """
                    이벤트를 수정한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 부분 수정이 아니라 전체 교체다. 바꾸지 않은 값도 모두 보낸다.
                    - `sections`는 보낸 목록으로 통째로 교체된다. 공지와 달리 `endAt`은 필수다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 수정할 수 있다. 단 당첨자 발표가 등록된 이벤트는 수정할 수 없다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`, `GlobalErrorCode.INVALID_REQUEST`), 종료 일시가 시작 일시보다 늦지 않음 (`PostErrorCode.INVALID_POST_PERIOD`), 또는 참여 버튼 값 조합이 잘못됨 (`PostErrorCode.ACTION_LABEL_REQUIRED`, `PostErrorCode.ACTION_URL_REQUIRED`, `PostErrorCode.INVALID_ACTION_FIELDS`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 이벤트가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
            @ApiResponse(responseCode = "409", description = "당첨자 발표가 등록된 이벤트 (`PostErrorCode.EVENT_LOCKED_BY_WINNER`)"),
    })
    @PutMapping("/{postId}")
    public CommonResponse<Void> updateEvent(
            @Parameter(description = "글 ID") @PathVariable @Positive Long postId,
            @Valid @RequestBody AdminEventRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminEventCommandService.updateEvent(principal.memberId(), postId, request);
        return CommonResponse.success(null);
    }

    @Operation(
            summary = "관리자 이벤트 삭제",
            description = """
                    이벤트와 항목을 삭제한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 완전히 삭제되어 복구할 수 없다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 삭제할 수 있다. 단 당첨자 발표가 등록된 이벤트는 삭제할 수 없다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 이벤트가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
            @ApiResponse(responseCode = "409", description = "당첨자 발표가 등록된 이벤트 (`PostErrorCode.EVENT_LOCKED_BY_WINNER`)"),
    })
    @DeleteMapping("/{postId}")
    public CommonResponse<Void> deleteEvent(
            @Parameter(description = "글 ID") @PathVariable @Positive Long postId,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminEventCommandService.deleteEvent(principal.memberId(), postId);
        return CommonResponse.success(null);
    }
}
