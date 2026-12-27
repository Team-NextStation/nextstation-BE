package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.image.service.command.ImageCommandService;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminEventRequest;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCreateResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdminEventCommandService {

    private final AdminGuard adminGuard;
    private final PostRepository postRepository;
    private final PostSectionCommandService postSectionCommandService;
    private final ImageCommandService imageCommandService;

    public AdminPostCreateResponse createEvent(Long memberId, AdminEventRequest request) {
        adminGuard.requireAdmin(memberId);
        imageCommandService.validateEventImageUrl(request.imageUrl());

        Post post = postRepository.save(Post.event(
                memberId, request.title(), request.imageUrl(), request.startAt(), request.endAt(),
                request.isPopup(), request.target(), request.actionType(), request.actionLabel(), request.actionUrl()));
        postSectionCommandService.createSections(post, request.sections());

        log.info("이벤트 등록 완료: memberId={}, postId={}", memberId, post.getId());
        return new AdminPostCreateResponse(post.getId());
    }

    public void updateEvent(Long memberId, Long postId, AdminEventRequest request) {
        adminGuard.requireAdmin(memberId);

        Post post = getEventForUpdate(memberId, postId);
        validateNotLockedByWinner(postId);
        imageCommandService.validateEventImageUrl(request.imageUrl());
        String previousImageUrl = post.getImageUrl();
        post.updateEvent(
                request.title(), request.imageUrl(), request.startAt(), request.endAt(),
                request.isPopup(), request.target(), request.actionType(), request.actionLabel(), request.actionUrl());
        postSectionCommandService.replaceSections(post, request.sections());

        if (!previousImageUrl.equals(request.imageUrl())) {
            scheduleImageDeletion(previousImageUrl, memberId);
        }

        log.info("이벤트 수정 완료: memberId={}, postId={}", memberId, postId);
    }

    public void deleteEvent(Long memberId, Long postId) {
        adminGuard.requireAdmin(memberId);

        Post post = getEventForUpdate(memberId, postId);
        validateNotLockedByWinner(postId);
        String imageUrl = post.getImageUrl();
        postSectionCommandService.deleteSections(post);
        postRepository.delete(post);

        scheduleImageDeletion(imageUrl, memberId);

        log.info("이벤트 삭제 완료: memberId={}, postId={}", memberId, postId);
    }

    // 당첨자 발표가 등록되면 발표 내용이 가리키는 원문이 바뀌거나 사라지면 안 되므로 수정·삭제를 막는다.
    // REPEATABLE READ에서 일반 조회(existsByEventId)는 이 트랜잭션에서 먼저 실행된 다른 조회(예: requireAdmin)가
    // 만든 스냅샷을 그대로 읽어, 이벤트 잠금을 기다리는 동안 커밋된 발표 등록을 놓칠 수 있다.
    // 잠금 조회(findByEventIdForUpdate)는 스냅샷과 무관하게 항상 최신 커밋 값을 읽으므로 이걸 써야 한다.
    private void validateNotLockedByWinner(Long postId) {
        if (postRepository.findByEventIdForUpdate(postId).isPresent()) {
            log.warn("당첨자 발표가 등록된 이벤트의 수정/삭제 시도: postId={}", postId);
            throw new CustomException(PostErrorCode.EVENT_LOCKED_BY_WINNER);
        }
    }

    // 공지·당첨자 발표는 검증과 삭제 절차가 달라 이벤트 API로 다룰 수 없다.
    private Post getEventForUpdate(Long memberId, Long postId) {
        return postRepository.findByIdForUpdate(postId)
                .filter(post -> post.getType() == PostType.EVENT)
                .orElseThrow(() -> {
                    log.warn("존재하지 않거나 이벤트가 아닌 글의 수정/삭제 시도: memberId={}, postId={}", memberId, postId);
                    return new CustomException(PostErrorCode.POST_NOT_FOUND);
                });
    }

    // 옛 이미지 S3 삭제는 트랜잭션 커밋 이후로 미룬다. 커밋 전에 지우면 S3 오류 하나로
    // 이미 반영된 글 변경까지 롤백되고, 삭제 자체도 롤백될 경우 아직 참조 중인 이미지가 지워질 수 있다.
    private void scheduleImageDeletion(String imageUrl, Long memberId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // 트랜잭션 밖에서 호출된 경우(예: 테스트)를 위한 폴백 — 정상 흐름에서는 항상 @Transactional 안이라 아래 분기를 탄다
            deleteImage(imageUrl, memberId);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteImage(imageUrl, memberId);
            }
        });
    }

    private void deleteImage(String imageUrl, Long memberId) {
        try {
            imageCommandService.deleteImage(imageUrl, memberId);
        } catch (Exception e) {
            // 커밋 이후 실행이라 실패해도 이벤트 등록/수정/삭제 자체는 이미 성공한 상태 — 로그만 남기고 무시한다 (S3에 orphan 파일만 남음)
            log.warn("이벤트 이미지 삭제 실패(무시): memberId={}, imageUrl={}", memberId, imageUrl, e);
        }
    }
}
