package com.cotato.nextstation.domain.post.controller;

import com.cotato.nextstation.domain.post.service.command.PostHideCommandService;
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
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Post")
@RestController
@RequiredArgsConstructor
@Validated
@RequestMapping("/api/v1/posts")
public class PostHideController {

    private final PostHideCommandService postHideCommandService;

    @Operation(summary = "이벤트 오늘 하루 숨김 처리",
            description = "이벤트 팝업에서 '오늘 하루 보지 않기'를 선택했을 때 호출한다. "
                    + "호출 시점부터 24시간 동안 해당 이벤트를 팝업 후보에서 숨기며, 이미 숨겨둔 상태에서 다시 호출하면 "
                    + "호출 시점 기준으로 24시간이 갱신된다.")
    @SecurityRequirement(name = "accessTokenAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "처리 성공"),
            @ApiResponse(responseCode = "400", description = "잘못된 게시글 ID"),
            @ApiResponse(responseCode = "401", description = "인증 실패"),
            @ApiResponse(responseCode = "404", description = "존재하지 않거나 이벤트가 아닌 글 또는 회원")
    })
    @PutMapping("/{postId}/hide-today")
    public CommonResponse<Void> hideToday(
            @Parameter(description = "이벤트 글 ID") @PathVariable @Positive Long postId,
            @Parameter(hidden = true) @AuthenticationPrincipal JwtPrincipal principal) {
        postHideCommandService.hideToday(principal.memberId(), postId);
        return CommonResponse.success(null);
    }
}
