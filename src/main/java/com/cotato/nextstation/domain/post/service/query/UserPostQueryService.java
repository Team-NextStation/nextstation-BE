package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.converter.UserPostConverter;
import com.cotato.nextstation.domain.post.dto.response.UserPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.UserPostUnreadResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.EventHideRepository;
import com.cotato.nextstation.domain.post.repository.PostReadRepository;
import com.cotato.nextstation.domain.post.repository.UserPostListView;
import com.cotato.nextstation.domain.post.repository.UserPostQueryRepository;
import com.cotato.nextstation.domain.post.repository.UserPostQueryRepository.UnreadPostView;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.util.CursorData;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserPostQueryService {

    private static final int DEFAULT_SIZE = 10;
    private static final int MAX_SIZE = 50;

    // 이벤트는 오늘 하루 숨김 처리됐을 수 있어 그만큼 걸러질 걸 감안해 여유 있게 가져온다.
    private static final int UNREAD_CANDIDATE_LIMIT = 5;

    private final MemberRepository memberRepository;
    private final UserPostQueryRepository userPostQueryRepository;
    private final PostReadRepository postReadRepository;
    private final EventHideRepository eventHideRepository;
    private final UserPostConverter userPostConverter;

    public UserPostUnreadResponse getUnread(Long memberId, PostPlatform platform) {
        Member member = findMember(memberId);
        LocalDateTime now = LocalDateTime.now();
        List<UnreadPostView> candidates = userPostQueryRepository.findUnreadPosts(member.getId(),
                member.getCreatedAt(), now, targets(platform), PageRequest.of(0, UNREAD_CANDIDATE_LIMIT));
        boolean hasUnread = candidates.stream().anyMatch(post -> post.getType() != PostType.EVENT
                || !eventHideRepository.isHiddenToday(memberId, post.getPostId()));
        return new UserPostUnreadResponse(hasUnread);
    }

    public UserPostListResponse getPosts(Long memberId, PostPlatform platform, String cursor, Integer size) {
        Member member = findMember(memberId);
        LocalDateTime now = LocalDateTime.now();
        int pageSize = resolveSize(size);
        CursorData cursorData = resolveCursor(cursor);
        List<UserPostListView> posts = userPostQueryRepository.findVisiblePosts(now, targets(platform),
                cursorData == null ? null : cursorData.dateTimeValue(),
                cursorData == null ? null : cursorData.id(), PageRequest.of(0, pageSize + 1));

        boolean hasNext = posts.size() > pageSize;
        List<UserPostListView> page = hasNext ? posts.subList(0, pageSize) : posts;
        Set<Long> reads = readIds(memberId, page.stream().map(UserPostListView::getPostId).toList());
        String nextCursor = null;
        if (hasNext) {
            UserPostListView last = page.get(page.size() - 1);
            nextCursor = new CursorData(last.getPostId(), null, last.getStartAt()).encode();
        }
        return new UserPostListResponse(page.stream()
                .map(post -> userPostConverter.toListItem(post, member.getCreatedAt(), now, reads)).toList(),
                nextCursor, hasNext);
    }

    public UserPostDetailResponse getPost(Long memberId, Long postId, PostPlatform platform) {
        Member member = findMember(memberId);
        LocalDateTime now = LocalDateTime.now();
        List<PostTarget> targets = targets(platform);
        Post requested = findVisiblePost(postId, now, targets);

        // 발표는 독립 목록 항목이지만 상세 화면은 원래 이벤트를 사용한다.
        Post post = requested.getType() == PostType.WINNER
                ? findVisiblePost(requested.getEventId(), now, targets) : requested;
        Post winner = requested.getType() == PostType.WINNER ? requested :
                post.getType() == PostType.EVENT
                        ? userPostQueryRepository.findVisibleWinner(post.getId(), now, targets).orElse(null) : null;
        List<Long> ids = winner == null ? List.of(post.getId()) : List.of(post.getId(), winner.getId());
        Map<Long, List<PostSection>> sections = userPostQueryRepository.findSections(ids).stream()
                .collect(Collectors.groupingBy(s -> s.getPost().getId()));
        return userPostConverter.toDetail(post, winner, sections, member.getCreatedAt(), now, readIds(memberId, ids));
    }

    private Member findMember(Long memberId) {
        return memberRepository.findById(memberId).filter(member -> !member.isWithdrawn())
                .orElseThrow(() -> new CustomException(MemberErrorCode.MEMBER_NOT_FOUND));
    }

    private Post findVisiblePost(Long postId, LocalDateTime now, List<PostTarget> targets) {
        return userPostQueryRepository.findVisiblePost(postId, now, targets)
                .orElseThrow(() -> new CustomException(PostErrorCode.POST_NOT_FOUND));
    }

    private Set<Long> readIds(Long memberId, List<Long> postIds) {
        return postIds.isEmpty() ? Set.of() : Set.copyOf(postReadRepository.findReadPostIds(memberId, postIds));
    }

    private List<PostTarget> targets(PostPlatform platform) {
        return List.of(PostTarget.ALL, PostTarget.valueOf(platform.name()));
    }

    private int resolveSize(Integer size) {
        if (size == null) return DEFAULT_SIZE;
        if (size < 1 || size > MAX_SIZE) throw new CustomException(GlobalErrorCode.INVALID_PAGE_SIZE);
        return size;
    }

    private CursorData resolveCursor(String cursor) {
        CursorData data = CursorData.decode(cursor);
        if (cursor != null && !cursor.isBlank() && (data == null || data.id() == null || data.id() <= 0
                || data.dateTimeValue() == null || data.longValue() != null)) {
            throw new CustomException(GlobalErrorCode.INVALID_CURSOR);
        }
        return data;
    }
}
