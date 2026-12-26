package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.converter.AdminPostConverter;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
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
@Transactional(readOnly = true)
public class AdminPostQueryService {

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

        return adminPostConverter.toDetailResponse(post, sections, authorNickname, LocalDateTime.now());
    }
}
