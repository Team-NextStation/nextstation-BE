package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminWinnerRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.service.command.AdminWinnerCommandService;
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

@Tag(name = "Admin Winner")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/admin/events/{eventId}/winner")
public class AdminWinnerController {

    private final AdminWinnerCommandService adminWinnerCommandService;

    @Operation(
            summary = "관리자 당첨자 발표 등록",
            description = """
                    이벤트의 당첨자 발표를 등록한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 이벤트당 발표는 1건만 등록할 수 있다.
                    - 게시 예정인 이벤트에는 등록할 수 없다.
                    - `startAt`은 대상 이벤트의 게시 종료 일시보다 이르면 안 된다 (같은 시각은 허용).
                    - 노출 대상은 대상 이벤트의 노출 대상을 그대로 따른다. 홈 팝업 노출은 없음으로 고정되며 종료 일시도 없다.
                    - 발표가 등록되면 대상 이벤트의 원문은 더 이상 수정·삭제할 수 없다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "등록 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`), 발표 일시가 이벤트 종료 일시보다 이름 (`PostErrorCode.INVALID_WINNER_PERIOD`) 또는 이벤트에 게시 종료 일시가 없음 (`PostErrorCode.EVENT_END_AT_REQUIRED_FOR_WINNER`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 이벤트가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
            @ApiResponse(responseCode = "409", description = "게시 예정인 이벤트 (`PostErrorCode.WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT`) 또는 이미 발표가 등록됨 (`PostErrorCode.WINNER_ALREADY_EXISTS`)"),
    })
    @PostMapping
    public CommonResponse<AdminPostCreateResponse> createWinner(
            @Parameter(description = "이벤트 글 ID") @PathVariable @Positive Long eventId,
            @Valid @RequestBody AdminWinnerRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        return CommonResponse.success(adminWinnerCommandService.createWinner(principal.memberId(), eventId, request));
    }

    @Operation(
            summary = "관리자 당첨자 발표 수정",
            description = """
                    이벤트의 당첨자 발표를 수정한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 부분 수정이 아니라 전체 교체다. 바꾸지 않은 값도 모두 보낸다.
                    - `startAt`은 대상 이벤트의 게시 종료 일시보다 이르면 안 된다 (같은 시각은 허용).
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`), 발표 일시가 이벤트 종료 일시보다 이름 (`PostErrorCode.INVALID_WINNER_PERIOD`) 또는 이벤트에 게시 종료 일시가 없음 (`PostErrorCode.EVENT_END_AT_REQUIRED_FOR_WINNER`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 이벤트 또는 발표 (`PostErrorCode.POST_NOT_FOUND`)"),
    })
    @PutMapping
    public CommonResponse<Void> updateWinner(
            @Parameter(description = "이벤트 글 ID") @PathVariable @Positive Long eventId,
            @Valid @RequestBody AdminWinnerRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminWinnerCommandService.updateWinner(principal.memberId(), eventId, request);
        return CommonResponse.success(null);
    }

    @Operation(
            summary = "관리자 당첨자 발표 삭제",
            description = """
                    이벤트의 당첨자 발표를 삭제한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 완전히 삭제되어 복구할 수 없다.
                    - 삭제하면 대상 이벤트의 원문을 다시 수정·삭제할 수 있다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 발표 (`PostErrorCode.POST_NOT_FOUND`)"),
    })
    @DeleteMapping
    public CommonResponse<Void> deleteWinner(
            @Parameter(description = "이벤트 글 ID") @PathVariable @Positive Long eventId,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminWinnerCommandService.deleteWinner(principal.memberId(), eventId);
        return CommonResponse.success(null);
    }
}
