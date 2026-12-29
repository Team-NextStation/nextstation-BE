package com.cotato.nextstation.domain.post.dto.response;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "관리자 공지/이벤트 상세")
public record AdminPostDetailResponse(

        @Schema(description = "글 ID", example = "1")
        Long postId,

        @Schema(description = "글 종류. NOTICE 또는 EVENT", example = "NOTICE")
        PostType type,

        @Schema(description = "조회 시점의 게시 상태", example = "PUBLISHED")
        PostStatus status,

        @Schema(description = "제목", example = "2027년 1월 업데이트")
        String title,

        @Schema(description = "항목 목록. 노출 순서대로 정렬된다")
        List<PostSectionResponse> sections,

        @Schema(description = "노출 대상", example = "ALL")
        PostTarget target,

        @Schema(description = "게시 시작 일시", example = "2027-01-05T10:00:00")
        LocalDateTime startAt,

        @Schema(description = "게시 종료 일시. 종료 없이 계속 게시되는 글이면 null", example = "2027-01-31T23:59:00")
        LocalDateTime endAt,

        @Schema(description = "홈 팝업 노출 여부", example = "true")
        boolean isPopup,

        @Schema(description = "이벤트 이미지 URL. 공지면 null")
        String imageUrl,

        @Schema(description = "이벤트 참여 버튼의 이동 위치. 공지이거나 버튼이 없으면 null", example = "EXTERNAL_LINK")
        ActionType actionType,

        @Schema(description = "이벤트 참여 버튼 문구. 공지이거나 버튼이 없으면 null", example = "참여하기")
        String actionLabel,

        @Schema(description = "이벤트 참여 버튼의 외부 링크. actionType이 EXTERNAL_LINK가 아니면 null")
        String actionUrl,

        @Schema(description = "작성자 닉네임. 작성자가 탈퇴해 회원 정보가 삭제됐으면 null", example = "환승이")
        String authorNickname,

        @Schema(description = "당첨자 발표. 발표 일시 전인 예약 발표도 포함하며, 공지이거나 등록된 발표가 없으면 null")
        Winner winner
) {

    @Schema(name = "AdminPostWinner", description = "이벤트에 등록된 당첨자 발표")
    public record Winner(

            @Schema(description = "발표 제목", example = "당첨자 발표")
            String title,

            @Schema(description = "발표 본문", example = "당첨을 축하드려요! 여행토끼 · 환승고양이 · 겨울산책")
            String content,

            @Schema(description = "발표 일시. 현재보다 이후면 아직 사용자에게 공개되지 않은 예약 발표다", example = "2027-01-20T10:00:00")
            LocalDateTime startAt
    ) {
    }
}
