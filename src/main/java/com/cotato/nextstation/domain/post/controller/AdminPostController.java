package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostListResponse;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Post")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/admin/posts")
public class AdminPostController {

    private final AdminPostQueryService adminPostQueryService;

    @Operation(
            summary = "관리자 공지/이벤트 목록 조회",
            description = """
                    공지 또는 이벤트 목록을 게시 시작 일시 최신순으로 조회한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - `type`으로 공지 탭(`NOTICE`)과 이벤트 탭(`EVENT`)을 구분한다. `WINNER`는 400이다.
                    - `status`를 보내면 해당 게시 상태의 글만 조회한다. 시작 일시 정각부터 게시 중, 종료 일시 정각부터 게시 종료다.
                    - `keyword`는 제목에 포함된 글을 찾는다. 앞뒤 공백은 무시하며 공백만 보내면 검색하지 않는다.
                    - 다음 페이지는 응답의 `nextCursor`를 `cursor`로 보낸다. 필터나 검색어를 바꾸면 커서 없이 처음부터 조회한다.
                    """
    )
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`type` 누락 또는 `WINNER`, 잘못된 `type`·`status` 값 (`GlobalErrorCode.INVALID_REQUEST`), `size` 범위를 벗어남 (`GlobalErrorCode.VALIDATION_ERROR`), 커서가 잘못됨 (`GlobalErrorCode.INVALID_CURSOR`)"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료 (`GlobalErrorCode.UNAUTHORIZED`, `GlobalErrorCode.INVALID_TOKEN`, `GlobalErrorCode.EXPIRED_TOKEN`)"),
            @ApiResponse(responseCode = "403", description = "관리자가 아님 (`GlobalErrorCode.FORBIDDEN`)"),
    })
    @GetMapping
    public CommonResponse<AdminPostListResponse> getPosts(
            @Parameter(description = "글 종류 탭. NOTICE 또는 EVENT", required = true) @RequestParam PostType type,
            @Parameter(description = "게시 상태 필터. 없으면 전체") @RequestParam(required = false) PostStatus status,
            @Parameter(description = "제목 검색어") @RequestParam(required = false) String keyword,
            @Parameter(description = "다음 페이지 커서. 첫 페이지면 생략") @RequestParam(required = false) String cursor,
            @Parameter(description = "페이지 크기. 1~50, 기본 10") @RequestParam(required = false) @Min(1) @Max(50) Integer size,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        return CommonResponse.success(
                adminPostQueryService.getPosts(principal.memberId(), type, status, keyword, cursor, size));
    }

    @Operation(
            summary = "관리자 공지/이벤트 상세 조회",
            description = """
                    공지 또는 이벤트의 상세 내용을 조회한다. 관리자(ADMIN, ACTIVE)만 호출할 수 있다.
                    - 공지와 이벤트가 함께 사용하며 `type`으로 구분한다. 수정 화면의 기존 값도 이 응답으로 채운다.
                    - 게시 예정, 게시 중, 게시 종료 상태 모두 조회할 수 있다.
                    - 공지면 `imageUrl`, `actionType`, `actionLabel`, `actionUrl`은 null이다.
                    - 당첨자 발표가 등록된 이벤트면 `winner`에 발표 내용을 담는다. 발표 일시 전인 예약 발표도 포함한다.
                    - 공지이거나 등록된 발표가 없으면 `winner`는 null이다.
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
