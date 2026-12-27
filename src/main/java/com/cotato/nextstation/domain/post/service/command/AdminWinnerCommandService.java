package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminWinnerRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdminWinnerCommandService {

    private final AdminGuard adminGuard;
    private final PostRepository postRepository;
    private final PostSectionCommandService postSectionCommandService;

    public AdminPostCreateResponse createWinner(Long memberId, Long eventId, AdminWinnerRequest request) {
        adminGuard.requireAdmin(memberId);

        Post event = getEventForWinner(memberId, eventId);
        validateEventPublishable(eventId, event);
        validateNoExistingWinner(eventId);

        // 발표 글의 노출 종료 시각을 이벤트와 동기화한다 (발표만 따로 더 오래/짧게 노출되지 않도록).
        Post winner = postRepository.save(
                Post.winner(memberId, eventId, request.title(), request.startAt(), event.getEndAt(), event.getTarget()));
        postSectionCommandService.createSections(winner, List.of(new PostSectionRequest(null, request.content())));

        log.info("당첨자 발표 등록 완료: memberId={}, eventId={}, postId={}", memberId, eventId, winner.getId());
        return new AdminPostCreateResponse(winner.getId());
    }

    public void updateWinner(Long memberId, Long eventId, AdminWinnerRequest request) {
        adminGuard.requireAdmin(memberId);

        Post event = getEventForWinner(memberId, eventId);
        Post winner = getWinnerForUpdate(memberId, eventId);
        // 발표 글의 노출 종료 시각을 이벤트와 동기화한다 (발표만 따로 더 오래/짧게 노출되지 않도록).
        winner.updateWinner(request.title(), request.startAt(), event.getEndAt());
        postSectionCommandService.replaceSections(winner, List.of(new PostSectionRequest(null, request.content())));

        log.info("당첨자 발표 수정 완료: memberId={}, eventId={}", memberId, eventId);
    }

    public void deleteWinner(Long memberId, Long eventId) {
        adminGuard.requireAdmin(memberId);

        Post winner = getWinnerForUpdate(memberId, eventId);
        postSectionCommandService.deleteSections(winner);
        postRepository.delete(winner);

        log.info("당첨자 발표 삭제 완료: memberId={}, eventId={}", memberId, eventId);
    }

    // 이벤트 행도 잠가서 발표 등록 도중 원문이 수정·삭제되는 것을 막는다.
    private Post getEventForWinner(Long memberId, Long eventId) {
        return postRepository.findByIdForUpdate(eventId)
                .filter(post -> post.getType() == PostType.EVENT)
                .orElseThrow(() -> {
                    log.warn("존재하지 않거나 이벤트가 아닌 글에 당첨자 발표 시도: memberId={}, eventId={}", memberId, eventId);
                    return new CustomException(PostErrorCode.POST_NOT_FOUND);
                });
    }

    // 게시 예정인 이벤트는 아직 참여자가 있을 수 없으므로 발표 등록 대상이 아니다.
    private void validateEventPublishable(Long eventId, Post event) {
        if (event.getStatus(LocalDateTime.now()) == PostStatus.SCHEDULED) {
            log.warn("게시 예정인 이벤트에 당첨자 발표 등록 시도: eventId={}", eventId);
            throw new CustomException(PostErrorCode.WINNER_NOT_ALLOWED_FOR_SCHEDULED_EVENT);
        }
    }

    // REPEATABLE READ에서 일반 조회(existsByEventId)는 이 트랜잭션에서 먼저 실행된 다른 조회(예: requireAdmin)가
    // 만든 스냅샷을 그대로 읽어, 이벤트 잠금을 기다리는 동안 커밋된 발표 등록을 놓칠 수 있다.
    // 잠금 조회(findByEventIdForUpdate)는 스냅샷과 무관하게 항상 최신 커밋 값을 읽으므로 이걸 써야 한다.
    private void validateNoExistingWinner(Long eventId) {
        if (postRepository.findByEventIdForUpdate(eventId).isPresent()) {
            throw new CustomException(PostErrorCode.WINNER_ALREADY_EXISTS);
        }
    }

    // 당첨자 발표는 eventId로만 조회·수정·삭제된다 (postId는 클라이언트가 모름).
    private Post getWinnerForUpdate(Long memberId, Long eventId) {
        return postRepository.findByEventIdForUpdate(eventId)
                .orElseThrow(() -> {
                    log.warn("존재하지 않는 당첨자 발표의 수정/삭제 시도: memberId={}, eventId={}", memberId, eventId);
                    return new CustomException(PostErrorCode.POST_NOT_FOUND);
                });
    }
}
