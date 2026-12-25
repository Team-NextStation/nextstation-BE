package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.PostRead;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PostReadRepository extends JpaRepository<PostRead, Long> {

    boolean existsByMember_IdAndPost_Id(Long memberId, Long postId);
}
