package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostRead;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostReadRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class PostReadCommandService {

    private final MemberRepository memberRepository;
    private final PostRepository postRepository;
    private final PostReadRepository postReadRepository;

    public void markAsRead(Long memberId, Long postId, PostPlatform platform) {
        // 회원별 요청만 직렬화한다. 다른 회원의 같은 게시글 읽음 요청은 서로 막지 않는다.
        Member member = memberRepository.findByIdForPostRead(memberId)
                .filter(found -> !found.isWithdrawn())
                .orElseThrow(() -> new CustomException(MemberErrorCode.MEMBER_NOT_FOUND));

        Post post = postRepository.findByIdForRead(postId)
                .orElseThrow(() -> new CustomException(PostErrorCode.POST_NOT_FOUND));
        LocalDateTime now = LocalDateTime.now();
        if (post.getStatus(now) == PostStatus.SCHEDULED || !platform.matches(post.getTarget())) {
            throw new CustomException(PostErrorCode.POST_NOT_FOUND);
        }

        // 발표 자체가 ALL이어도 원래 이벤트의 플랫폼을 확인한다. 부모에 쓰기 잠금을 추가하지 않는다.
        if (post.getType() == PostType.WINNER) {
            if (post.getEventId() == null) {
                throw new CustomException(PostErrorCode.POST_NOT_FOUND);
            }
            postRepository.findById(post.getEventId())
                    .filter(event -> event.getType() == PostType.EVENT
                            && event.getStatus(now) != PostStatus.SCHEDULED && platform.matches(event.getTarget()))
                    .orElseThrow(() -> new CustomException(PostErrorCode.POST_NOT_FOUND));
        }

        if (!postReadRepository.existsByMember_IdAndPost_Id(memberId, postId)) {
            postReadRepository.save(PostRead.of(member, post, now));
        }
    }
}
