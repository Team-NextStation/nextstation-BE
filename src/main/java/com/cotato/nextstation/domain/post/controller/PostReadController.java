package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.service.command.PostReadCommandService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Post")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/posts")
public class PostReadController {

    private final PostReadCommandService postReadCommandService;

    @Operation(summary = "사용자 소식 읽음 처리",
            description = "홈 팝업이 실제 노출되거나 소식 상세를 확인할 때 호출한다. 반복 요청은 최초 읽음 일시를 유지한다. 종료된 소식도 읽음 처리할 수 있다.")
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "읽음 처리 성공 (이미 읽은 경우 포함)"),
            @ApiResponse(responseCode = "400", description = "잘못된 게시글 ID 또는 플랫폼"),
            @ApiResponse(responseCode = "401", description = "accessToken 누락, 위변조 또는 만료"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 접근할 수 없는 게시글 또는 회원")
    })
    @PutMapping("/{postId}/read")
    public CommonResponse<Void> markAsRead(
            @Parameter(description = "게시글 ID") @PathVariable @Positive Long postId,
            @Parameter(description = "현재 요청 플랫폼 (IOS, ANDROID, WEB)") @RequestParam PostPlatform platform,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        postReadCommandService.markAsRead(principal.memberId(), postId, platform);
        return CommonResponse.success(null);
    }
}
