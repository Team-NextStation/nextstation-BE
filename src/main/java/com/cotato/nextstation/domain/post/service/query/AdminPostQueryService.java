package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.converter.AdminPostConverter;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostListResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository.AdminPostView;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.util.CursorData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.query.EscapeCharacter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminPostQueryService {

    private static final int DEFAULT_SIZE = 10;
    private static final EscapeCharacter LIKE_ESCAPE = EscapeCharacter.of('!');

    private final AdminGuard adminGuard;
    private final PostRepository postRepository;
    private final PostSectionRepository postSectionRepository;
    private final MemberRepository memberRepository;
    private final AdminPostConverter adminPostConverter;

    public AdminPostDetailResponse getPostDetail(Long memberId, Long postId) {
        adminGuard.requireAdmin(memberId);

        // 당첨자 발표는 이벤트에 딸린 글이라 단독 상세를 제공하지 않는다.
        Post post = postRepository.findById(postId)
                .filter(found -> found.getType() != PostType.WINNER)
                .orElseThrow(() -> {
                    log.warn("존재하지 않거나 공지/이벤트가 아닌 글의 상세 조회 시도: memberId={}, postId={}", memberId, postId);
                    return new CustomException(PostErrorCode.POST_NOT_FOUND);
                });
        List<PostSection> sections = postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(postId);

        // 탈퇴 유예가 끝난 회원은 행이 삭제되지만 글은 남으므로 작성자가 없을 수 있다.
        String authorNickname = memberRepository.findById(post.getAuthorId())
                .map(Member::getNickname)
                .orElse(null);

        return adminPostConverter.toDetailResponse(
                post, sections, authorNickname, findWinner(post), LocalDateTime.now());
    }

    // 발표 수정 화면의 기존 값으로도 쓰이므로 발표 일시 전인 예약 발표도 함께 반환한다.
    private AdminPostDetailResponse.Winner findWinner(Post post) {
        if (post.getType() != PostType.EVENT) {
            return null;
        }
        return postRepository.findByEventId(post.getId())
                .map(winner -> adminPostConverter.toWinner(
                        winner, postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(winner.getId())))
                .orElse(null);
    }

    public AdminPostListResponse getPosts(Long memberId, PostType type, PostStatus status, String keyword,
                                          String cursor, Integer size) {
        adminGuard.requireAdmin(memberId);

        // 관리자 목록의 탭은 공지와 이벤트뿐이고, 당첨자 발표는 이벤트 카드의 발표 완료 여부로만 표시한다.
        if (type == PostType.WINNER) {
            log.warn("당첨자 발표 목록 조회 시도: memberId={}", memberId);
            throw new CustomException(GlobalErrorCode.INVALID_REQUEST);
        }

        int pageSize = size == null ? DEFAULT_SIZE : size;
        CursorData cursorData = decodeCursor(cursor);
        // 쿼리의 상태 조건과 응답의 상태 계산이 같은 시각을 기준으로 해야 경계에 걸린 글의 상태가 어긋나지 않는다.
        LocalDateTime now = LocalDateTime.now();

        List<AdminPostView> fetched = postRepository.findAdminPosts(
                type,
                status != null ? status.name() : null,
                toLikeKeyword(keyword),
                now,
                cursorData != null ? cursorData.dateTimeValue() : null,
                cursorData != null ? cursorData.id() : null,
                PageRequest.of(0, pageSize + 1));

        boolean hasNext = fetched.size() > pageSize;
        List<AdminPostView> pageContent = hasNext ? fetched.subList(0, pageSize) : fetched;

        String nextCursor = null;
        if (hasNext) {
            AdminPostView last = pageContent.get(pageContent.size() - 1);
            nextCursor = new CursorData(last.getPostId(), null, last.getStartAt()).encode();
        }

        return adminPostConverter.toListResponse(pageContent, now, nextCursor, hasNext);
    }

    // 목록은 시작 일시순이라 커서에는 시작 일시와 id만 들어 있어야 한다.
    private CursorData decodeCursor(String cursor) {
        CursorData cursorData = CursorData.decode(cursor);
        if (cursorData != null
                && (cursorData.id() == null || cursorData.dateTimeValue() == null || cursorData.longValue() != null)) {
            throw new CustomException(GlobalErrorCode.INVALID_CURSOR);
        }
        return cursorData;
    }

    private String toLikeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return LIKE_ESCAPE.escape(keyword.trim());
    }
}
