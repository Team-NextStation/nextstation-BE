package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.exception.MemberErrorCode;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.EventHideRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostHideCommandService {

    private final MemberRepository memberRepository;
    private final PostRepository postRepository;
    private final EventHideRepository eventHideRepository;

    // 숨김 상태는 Redis에만 쓰므로 MySQL 쓰기 트랜잭션은 필요 없고, 회원·글 조회만 readOnly로 묶는다.
    public void hideToday(Long memberId, Long postId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (member.isWithdrawn()) {
            throw new CustomException(MemberErrorCode.MEMBER_NOT_FOUND);
        }

        Post post = postRepository.findById(postId)
                .filter(found -> found.getType() == PostType.EVENT)
                .orElseThrow(() -> new CustomException(PostErrorCode.POST_NOT_FOUND));

        eventHideRepository.hideFor24Hours(memberId, post.getId());
    }
}
