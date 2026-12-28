package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.PostRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PostReadRepository extends JpaRepository<PostRead, Long> {

    boolean existsByMember_IdAndPost_Id(Long memberId, Long postId);

    @Query("SELECT r.post.id FROM PostRead r WHERE r.member.id = :memberId AND r.post.id IN :postIds")
    List<Long> findReadPostIds(@Param("memberId") Long memberId, @Param("postIds") Collection<Long> postIds);
}
