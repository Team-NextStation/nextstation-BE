package com.cotato.nextstation.domain.post.dto.response;

import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "관리자 공지/이벤트 목록 카드")
public record AdminPostCardResponse(

        @Schema(description = "글 ID", example = "1")
        Long postId,

        @Schema(description = "글 종류. NOTICE 또는 EVENT", example = "NOTICE")
        PostType type,

        @Schema(description = "조회 시점의 게시 상태", example = "PUBLISHED")
        PostStatus status,

        @Schema(description = "제목", example = "2027년 1월 업데이트")
        String title,

        @Schema(description = "카드에 표시할 첫 항목 본문의 앞 100자. 한 줄로 자르는 처리는 FE가 한다",
                example = "새로 추가된 역을 여행하고 스탬프를 모아 보세요.")
        String preview,

        @Schema(description = "이벤트 이미지 URL. 공지면 null")
        String imageUrl,

        @Schema(description = "게시 시작 일시", example = "2027-01-05T10:00:00")
        LocalDateTime startAt,

        @Schema(description = "게시 종료 일시. 종료 없이 계속 게시되는 글이면 null", example = "2027-01-31T23:59:00")
        LocalDateTime endAt,

        @Schema(description = "노출 대상", example = "ALL")
        PostTarget target,

        @Schema(description = "작성자 닉네임. 작성자가 탈퇴해 회원 정보가 삭제됐으면 null", example = "환승이")
        String authorNickname,

        @Schema(description = "당첨자 발표 완료 여부. 발표 일시가 지난 발표 글이 있으면 true이며, 공지는 항상 false", example = "false")
        boolean winnerAnnounced
) {
}
