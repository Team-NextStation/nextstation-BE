package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.MemberStatus;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.dto.response.PostPopupResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.repository.EventHideRepository;
import com.cotato.nextstation.domain.post.repository.PostReadRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 홈 진입 시 띄울 공지·이벤트 팝업 후보를 고른다.
 * <p>
 * 공지는 가장 최근에 게시한 1건만 후보로 삼는다. 이미 읽었으면 그 1건을 더 오래된 공지로
 * 대체하지 않고 이번 응답에서 제외한다 (동시 게시가 여러 건이면 나머지는 다음 실행에서 재판단).
 * <p>
 * 이벤트는 서로 다른 캠페인이 동시에 진행 중일 수 있어 공지와 달리 최신 2건까지 후보로 삼고,
 * 그중 오늘 하루 숨기지 않은 것을 전부(최대 2건) 반환한다 — 최신 이벤트를 숨겼다고 해서 그보다
 * 오래됐지만 여전히 진행 중인 다른 이벤트까지 함께 가려지지 않도록 하기 위함이다.
 * <p>
 * 한 번에 최대 3건(공지 0~1 + 이벤트 0~2)을 공지 먼저, 이벤트는 최신순으로 반환한다.
 * <p>
 * 비로그인(memberId == null)이면 읽음·오늘숨김 여부를 판별할 방법이 없으므로 필터링 없이
 * 최신 후보를 그대로 노출한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostPopupQueryService {

    private static final int EVENT_CANDIDATE_LIMIT = 2;

    private final MemberRepository memberRepository;
    private final PostRepository postRepository;
    private final PostSectionRepository postSectionRepository;
    private final PostReadRepository postReadRepository;
    private final EventHideRepository eventHideRepository;

    public List<PostPopupResponse> getPopups(Long memberId, PostPlatform platform) {
        if (memberId != null && !memberRepository.existsByIdAndStatusNot(memberId, MemberStatus.WITHDRAWN)) {
            throw new CustomException(MemberErrorCode.MEMBER_NOT_FOUND);
        }

        LocalDateTime now = LocalDateTime.now();
        List<PostTarget> targets = List.of(PostTarget.ALL, PostTarget.valueOf(platform.name()));

        List<PostPopupResponse> popups = new ArrayList<>();
        pickNotice(memberId, now, targets).ifPresent(popups::add);
        popups.addAll(pickEvents(memberId, now, targets));
        return popups;
    }

    private Optional<PostPopupResponse> pickNotice(Long memberId, LocalDateTime now, List<PostTarget> targets) {
        List<Post> candidates = postRepository.findPopupCandidates(PostType.NOTICE, now, targets, PageRequest.of(0, 1));
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        Post notice = candidates.get(0);
        if (memberId == null) {
            return Optional.of(toResponse(notice));
        }
        boolean alreadyRead = postReadRepository.existsByMember_IdAndPost_Id(memberId, notice.getId());
        return alreadyRead ? Optional.empty() : Optional.of(toResponse(notice));
    }

    private List<PostPopupResponse> pickEvents(Long memberId, LocalDateTime now, List<PostTarget> targets) {
        List<Post> candidates = postRepository.findPopupCandidates(
                PostType.EVENT, now, targets, PageRequest.of(0, EVENT_CANDIDATE_LIMIT));
        if (memberId == null) {
            return candidates.stream().map(this::toResponse).toList();
        }
        return candidates.stream()
                .filter(event -> !eventHideRepository.isHiddenToday(memberId, event.getId()))
                .map(this::toResponse)
                .toList();
    }

    private PostPopupResponse toResponse(Post post) {
        List<PostSectionResponse> sections = postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(post.getId())
                .stream()
                .map(section -> new PostSectionResponse(section.getSubtitle(), section.getContent()))
                .toList();
        return new PostPopupResponse(post.getId(), post.getType(), post.getTitle(), sections,
                post.getImageUrl(), post.getActionType(), post.getActionLabel(), post.getActionUrl());
    }
}
