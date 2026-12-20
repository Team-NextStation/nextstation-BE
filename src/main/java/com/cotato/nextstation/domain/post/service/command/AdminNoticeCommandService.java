package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminNoticeRequest;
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
public class AdminNoticeCommandService {

    private final AdminGuard adminGuard;
    private final PostRepository postRepository;
    private final PostSectionCommandService postSectionCommandService;

    public AdminPostCreateResponse createNotice(Long memberId, AdminNoticeRequest request) {
        adminGuard.requireAdmin(memberId);

        Post post = postRepository.save(Post.notice(
                memberId, request.title(), request.startAt(), request.endAt(), request.isPopup(), request.target()));
        postSectionCommandService.createSections(post, request.sections());

        log.info("공지 등록 완료: memberId={}, postId={}", memberId, post.getId());
        return new AdminPostCreateResponse(post.getId());
    }

    public void updateNotice(Long memberId, Long postId, AdminNoticeRequest request) {
        adminGuard.requireAdmin(memberId);

        Post post = getNoticeForUpdate(memberId, postId);
        post.updateNotice(
                request.title(), request.startAt(), request.endAt(), request.isPopup(), request.target());
        postSectionCommandService.replaceSections(post, request.sections());

        log.info("공지 수정 완료: memberId={}, postId={}", memberId, postId);
    }

    public void deleteNotice(Long memberId, Long postId) {
        adminGuard.requireAdmin(memberId);

        Post post = getNoticeForUpdate(memberId, postId);
        postSectionCommandService.deleteSections(post);
        postRepository.delete(post);

        log.info("공지 삭제 완료: memberId={}, postId={}", memberId, postId);
    }

    // 이벤트·당첨자 발표는 검증과 삭제 절차가 달라 공지 API로 다룰 수 없다.
    private Post getNoticeForUpdate(Long memberId, Long postId) {
        return postRepository.findByIdForUpdate(postId)
                .filter(post -> post.getType() == PostType.NOTICE)
                .orElseThrow(() -> {
                    log.warn("존재하지 않거나 공지가 아닌 글의 수정/삭제 시도: memberId={}, postId={}", memberId, postId);
                    return new CustomException(PostErrorCode.POST_NOT_FOUND);
                });
    }
}
