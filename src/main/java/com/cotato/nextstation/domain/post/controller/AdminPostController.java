package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.service.query.AdminPostQueryService;
import com.cotato.nextstation.global.common.response.CommonResponse;
import com.cotato.nextstation.global.security.AuthenticationPrincipal;
import com.cotato.nextstation.global.security.JwtPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Post")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/admin/posts")
public class AdminPostController {

    private final AdminPostQueryService adminPostQueryService;

    @Operation(
            summary = "관리자 공지/이벤트 상세 조회",
            description = """
                    공지 또는 이벤트의 상세 내용을 조회한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 공지와 이벤트가 함께 사용하며 `type`으로 구분한다. 수정 화면의 기존 값도 이 응답으로 채운다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 조회할 수 있다.
                    - 공지면 `imageUrl`, `actionType`, `actionLabel`, `actionUrl`은 null이다.
                    - 당첨자 발표 글의 ID로 조회하면 404를 반환한다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "글 ID가 양수가 아니거나 숫자가 아님 (`GlobalErrorCode.VALIDATION_ERROR`, `GlobalErrorCode.INVALID_REQUEST`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 공지/이벤트가 아닌 글 (`PostErrorCode.POST_NOT_FOUND`)"),
    })
    @GetMapping("/{postId}")
    public CommonResponse<AdminPostDetailResponse> getPostDetail(
            @Parameter(description = "글 ID") @PathVariable @Positive Long postId,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        return CommonResponse.success(adminPostQueryService.getPostDetail(principal.memberId(), postId));
    }
}
