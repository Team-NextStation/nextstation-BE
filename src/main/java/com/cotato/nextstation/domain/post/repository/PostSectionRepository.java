package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.PostSection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PostSectionRepository extends JpaRepository<PostSection, Long> {

    List<PostSection> findAllByPostIdOrderByDisplayOrderAsc(Long postId);

    // 항목을 교체할 때 새 항목의 INSERT보다 먼저 실행되어야 순서 유니크 제약에 걸리지 않으므로 벌크로 삭제한다.
    @Modifying
    @Query("DELETE FROM PostSection s WHERE s.post.id = :postId")
    void deleteAllByPostId(@Param("postId") Long postId);
}
