package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.request.AdminNoticeRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.service.command.AdminNoticeCommandService;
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

@Tag(name = "Admin Notice")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/admin/notices")
public class AdminNoticeController {

    private final AdminNoticeCommandService adminNoticeCommandService;

    @Operation(
            summary = "관리자 공지 등록",
            description = """
                    공지를 등록한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - `sections`는 1개 이상이며 배열 순서가 노출 순서다. 본문이 없는 항목은 400이므로 빈 항목은 빼고 보낸다.
                    - `startAt`이 현재보다 이전이면 바로 게시되고, 이후면 게시 예정이 된다.
                    - `endAt`이 null이면 종료 없이 계속 게시된다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "등록 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`, `GlobalErrorCode.INVALID_REQUEST`) 또는 종료 일시가 시작 일시보다 늦지 않음 (`PostErrorCode.INVALID_POST_PERIOD`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
    })
    @PostMapping
    public CommonResponse<AdminPostCreateResponse> createNotice(
            @Valid @RequestBody AdminNoticeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        return CommonResponse.success(adminNoticeCommandService.createNotice(principal.memberId(), request));
    }

    @Operation(
            summary = "관리자 공지 수정",
            description = """
                    공지를 수정한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 부분 수정이 아니라 전체 교체다. 바꾸지 않은 값도 모두 보낸다.
                    - `sections`는 보낸 목록으로 통째로 교체되며, `endAt`을 null로 보내면 종료일이 없어진다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 수정할 수 있다.
                    - 게시 예정 공지를 바로 게시하려면 `startAt`을 현재 시각으로 보낸다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "요청 값 검증 실패 (`GlobalErrorCode.VALIDATION_ERROR`, `GlobalErrorCode.INVALID_REQUEST`) 또는 종료 일시가 시작 일시보다 늦지 않음 (`PostErrorCode.INVALID_POST_PERIOD`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 공지가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
    })
    @PutMapping("/{postId}")
    public CommonResponse<Void> updateNotice(
            @Parameter(description = "글 ID") @PathVariable @Positive Long postId,
            @Valid @RequestBody AdminNoticeRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminNoticeCommandService.updateNotice(principal.memberId(), postId, request);
        return CommonResponse.success(null);
    }

    @Operation(
            summary = "관리자 공지 삭제",
            description = """
                    공지와 항목을 삭제한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 완전히 삭제되어 복구할 수 없다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 삭제할 수 있다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 공지가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
    })
    @DeleteMapping("/{postId}")
    public CommonResponse<Void> deleteNotice(
            @Parameter(description = "글 ID") @PathVariable @Positive Long postId,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        adminNoticeCommandService.deleteNotice(principal.memberId(), postId);
        return CommonResponse.success(null);
    }
}
