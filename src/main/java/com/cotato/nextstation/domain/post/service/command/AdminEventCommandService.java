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
        imageCommandService.validateEventImageUrl(request.imageUrl());

        Post post = getEventForUpdate(memberId, postId);
        post.updateEvent(
                request.title(), request.imageUrl(), request.startAt(), request.endAt(),
                request.isPopup(), request.target(), request.actionType(), request.actionLabel(), request.actionUrl());
        postSectionCommandService.replaceSections(post, request.sections());

        log.info("이벤트 수정 완료: memberId={}, postId={}", memberId, postId);
    }

    public void deleteEvent(Long memberId, Long postId) {
        adminGuard.requireAdmin(memberId);

        Post post = getEventForUpdate(memberId, postId);
        postSectionCommandService.deleteSections(post);
        postRepository.delete(post);

        log.info("이벤트 삭제 완료: memberId={}, postId={}", memberId, postId);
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
}
