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
import java.util.Set;

/**
 * 홈 진입 시 띄울 공지·이벤트 팝업 후보를 고른다.
 * <p>
 * 기능명세서 기준: 공지·이벤트 각각 가장 최근에 게시한 1건만 후보로 삼고(동시 게시가 여러 건이면
 * 나머지는 다음 실행에서 재판단), 공지는 읽었으면, 이벤트는 오늘 숨겼으면 후보에서 제외한다.
 * 한 번에 최대 2건(공지 0~1 + 이벤트 0~1)을 반환한다.
 * <p>
 * 비로그인(memberId == null)이면 읽음·오늘숨김 여부를 판별할 방법이 없으므로 필터링 없이
 * 최신 후보를 그대로 노출한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostPopupQueryService {

    // 최신 글이 읽음/오늘숨김이어도 그다음 후보를 바로 볼 수 있도록 여유를 두고 가져온다.
    private static final int CANDIDATE_LIMIT = 5;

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
        pickEvent(memberId, now, targets).ifPresent(popups::add);
        return popups;
    }

    private Optional<PostPopupResponse> pickNotice(Long memberId, LocalDateTime now, List<PostTarget> targets) {
        List<Post> candidates = postRepository.findPopupCandidates(
                PostType.NOTICE, now, targets, PageRequest.of(0, CANDIDATE_LIMIT));
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        if (memberId == null) {
            return Optional.of(toResponse(candidates.get(0)));
        }
        Set<Long> readIds = Set.copyOf(postReadRepository.findReadPostIds(
                memberId, candidates.stream().map(Post::getId).toList()));
        return candidates.stream()
                .filter(post -> !readIds.contains(post.getId()))
                .findFirst()
                .map(this::toResponse);
    }

    private Optional<PostPopupResponse> pickEvent(Long memberId, LocalDateTime now, List<PostTarget> targets) {
        List<Post> candidates = postRepository.findPopupCandidates(
                PostType.EVENT, now, targets, PageRequest.of(0, CANDIDATE_LIMIT));
        if (memberId == null) {
            return candidates.stream().findFirst().map(this::toResponse);
        }
        return candidates.stream()
                .filter(post -> !eventHideRepository.isHiddenToday(memberId, post.getId()))
                .findFirst()
                .map(this::toResponse);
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
