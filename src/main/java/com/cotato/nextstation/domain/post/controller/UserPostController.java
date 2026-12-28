package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.dto.response.PostPopupResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostUnreadResponse;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.service.query.PostPopupQueryService;
import com.cotato.nextstation.domain.post.service.query.UserPostQueryService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Post")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/posts")
public class UserPostController {

    private final UserPostQueryService userPostQueryService;
    private final PostPopupQueryService postPopupQueryService;

    @Operation(summary = "홈 진입 팝업 조회",
            description = "앱 진입 시 띄울 공지·이벤트 팝업 후보를 반환한다. 공지는 가장 최근에 게시한 1건만 후보로 삼으며 이미 읽었으면 "
                    + "제외한다(더 오래된 공지로 대체하지 않는다). 이벤트는 서로 다른 캠페인이 동시에 진행될 수 있어 최신 2건까지 후보로 "
                    + "삼고, 그중 오늘 하루 숨김 처리하지 않은 것을 전부 반환한다. 최대 3건(공지 0~1, 이벤트 0~2)을 공지 먼저·이벤트는 "
                    + "최신순으로 반환한다. 당첨자 발표는 팝업 대상이 아니다. 비로그인 사용자는 읽음·숨김 여부를 판별할 수 없으므로 "
                    + "필터링 없이 최신 후보를 그대로 반환한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공 (후보가 없으면 빈 목록)"),
            @ApiResponse(responseCode = "400", description = "잘못된 플랫폼"),
            @ApiResponse(responseCode = "404", description = "로그인 상태에서 토큰의 회원이 존재하지 않을 때")
    })
    @GetMapping("/popups")
    public CommonResponse<List<PostPopupResponse>> getPopups(
            @Parameter(hidden = true) @AuthenticationPrincipal(required = false) JwtPrincipal principal,
            @Parameter(description = "현재 요청 플랫폼 (IOS, ANDROID, WEB)") @RequestParam PostPlatform platform) {
        Long memberId = (principal != null) ? principal.memberId() : null;
        return CommonResponse.success(postPopupQueryService.getPopups(memberId, platform));
    }

    @Operation(summary = "홈 미확인 소식 존재 여부 조회",
            description = "accessToken은 선택이며 비로그인 요청은 hasUnread: false를 반환한다. "
                    + "로그인 회원은 현재 플랫폼에서 조회 가능한 미확인 소식이 하나 이상 있으면 true를 반환한다. "
                    + "가입 이전 소식(진행 중인 이벤트 제외) 및 게시 종료된 공지는 읽음으로 간주하고, 오늘 하루 숨김 처리된 "
                    + "이벤트는 미확인 집계에서 제외한다. 조회만으로 읽음 상태는 변경하지 않는다.")
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 플랫폼"),
            @ApiResponse(responseCode = "401", description = "제공한 토큰이 만료되었거나 유효하지 않음"),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 회원")
    })
    @GetMapping("/unread")
    public CommonResponse<UserPostUnreadResponse> getUnread(
            @Parameter(hidden = true) @AuthenticationPrincipal(required = false) JwtPrincipal principal,
            @Parameter(description = "현재 요청 플랫폼 (IOS, ANDROID, WEB)") @RequestParam PostPlatform platform) {
        if (principal == null) {
            return CommonResponse.success(new UserPostUnreadResponse(false));
        }
        return CommonResponse.success(userPostQueryService.getUnread(principal.memberId(), platform));
    }

    @Operation(summary = "사용자 소식 통합 목록 조회", description = "공지·이벤트·당첨자 발표를 게시 시작 일시 최신순으로 조회한다. 종료된 소식도 포함하며 플랫폼에 맞는 소식만 반환한다. 조회만으로 읽음 상태는 변경되지 않는다.")
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 플랫폼, 커서 또는 페이지 크기"),
            @ApiResponse(responseCode = "401", description = "인증 실패"),
            @ApiResponse(responseCode = "404", description = "존재하지 않는 회원")
    })
    @GetMapping
    public CommonResponse<UserPostListResponse> getPosts(
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal,
            @Parameter(description = "현재 요청 플랫폼 (IOS, ANDROID, WEB)") @RequestParam PostPlatform platform,
            @Parameter(description = "이전 응답의 nextCursor") @RequestParam(required = false) String cursor,
            @Parameter(description = "페이지 크기 (기본 10, 최대 50)") @RequestParam(required = false) Integer size) {
        return CommonResponse.success(userPostQueryService.getPosts(principal.memberId(), platform, cursor, size));
    }

    @Operation(summary = "사용자 소식 상세 조회", description = "공지 또는 이벤트 상세를 조회한다. 당첨자 발표 ID로 조회하면 원래 이벤트 상세와 공개된 발표를 반환한다. 상세 또는 발표의 실제 노출 시 기존 읽음 처리 API를 해당 postId로 호출한다.")
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 게시글 ID 또는 플랫폼"),
            @ApiResponse(responseCode = "401", description = "인증 실패"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 접근할 수 없는 소식 또는 회원")
    })
    @GetMapping("/{postId}")
    public CommonResponse<UserPostDetailResponse> getPost(
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal,
            @Parameter(description = "게시글 ID") @PathVariable @Positive Long postId,
            @Parameter(description = "현재 요청 플랫폼 (IOS, ANDROID, WEB)") @RequestParam PostPlatform platform) {
        return CommonResponse.success(userPostQueryService.getPost(principal.memberId(), postId, platform));
    }
}
