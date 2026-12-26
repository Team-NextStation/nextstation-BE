package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    // 같은 글의 삭제가 다른 수정·삭제와 겹치면 이미 삭제된 글을 변경하다 500이 발생하므로 글 단위로 한 번에 하나씩 처리한다.
    // 잠금을 기다린 요청은 빈 결과를 받아 404로 처리된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.id = :postId")
    Optional<Post> findByIdForUpdate(@Param("postId") Long postId);

    boolean existsByImageUrl(String imageUrl);

    boolean existsByEventId(Long eventId);

    // 당첨자 발표는 eventId로만 조회되므로(자신의 postId를 클라이언트가 모름) 수정·삭제 전에 이 쿼리로 잠근다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.eventId = :eventId")
    Optional<Post> findByEventIdForUpdate(@Param("eventId") Long eventId);
}
