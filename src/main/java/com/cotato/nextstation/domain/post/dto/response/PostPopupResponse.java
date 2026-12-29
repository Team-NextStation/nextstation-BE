package com.cotato.nextstation.domain.post.dto.response;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "홈 진입 팝업 항목")
public record PostPopupResponse(

        @Schema(description = "글 ID", example = "1")
        Long postId,

        @Schema(description = "글 종류. NOTICE 또는 EVENT", example = "NOTICE")
        PostType type,

        @Schema(description = "제목", example = "2027년 1월 업데이트")
        String title,

        @Schema(description = "항목 목록. 노출 순서대로 정렬된다")
        List<PostSectionResponse> sections,

        @Schema(description = "이벤트 이미지 URL. 공지면 null")
        String imageUrl,

        @Schema(description = "이벤트 참여 버튼의 이동 위치. 공지이거나 버튼이 없으면 null", example = "EXTERNAL_LINK")
        ActionType actionType,

        @Schema(description = "이벤트 참여 버튼 문구. 공지이거나 버튼이 없으면 null", example = "참여하기")
        String actionLabel,

        @Schema(description = "이벤트 참여 버튼의 외부 링크. actionType이 EXTERNAL_LINK가 아니면 null")
        String actionUrl
) {
}
