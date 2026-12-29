package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserPostQueryRepository extends Repository<Post, Long> {

    // 발표 자체의 target이 ALL이어도 원래 이벤트가 조회 가능한 플랫폼이어야 한다.
    String VISIBLE = """
            FROM Post p LEFT JOIN Post event
                ON event.id = p.eventId AND event.type = com.cotato.nextstation.domain.post.enums.PostType.EVENT
            WHERE p.startAt <= :now AND p.target IN :targets
              AND (p.type <> com.cotato.nextstation.domain.post.enums.PostType.WINNER
                   OR (event.id IS NOT NULL AND event.startAt <= :now AND event.target IN :targets))
            """;

    @Query("""
            SELECT p.id AS postId, p.type AS type, p.title AS title,
                   p.startAt AS startAt, p.endAt AS endAt, p.eventId AS eventId, event.title AS eventTitle
            """ + VISIBLE + """
              AND (:cursorStart IS NULL OR p.startAt < :cursorStart
                   OR (p.startAt = :cursorStart AND p.id < :cursorId))
            ORDER BY p.startAt DESC, p.id DESC
            """)
    List<UserPostListView> findVisiblePosts(@Param("now") LocalDateTime now,
                                          @Param("targets") Collection<PostTarget> targets,
                                          @Param("cursorStart") LocalDateTime cursorStart,
                                          @Param("cursorId") Long cursorId,
                                          Pageable pageable);

    @Query("SELECT p " + VISIBLE + " AND p.id = :postId")
    Optional<Post> findVisiblePost(@Param("postId") Long postId,
                                   @Param("now") LocalDateTime now,
                                   @Param("targets") Collection<PostTarget> targets);

    @Query("SELECT p " + VISIBLE + """
              AND p.type = com.cotato.nextstation.domain.post.enums.PostType.WINNER AND p.eventId = :eventId
            """)
    Optional<Post> findVisibleWinner(@Param("eventId") Long eventId,
                                     @Param("now") LocalDateTime now,
                                     @Param("targets") Collection<PostTarget> targets);

    // PostReadPolicy.isRead의 반대 조건을 DB에서 평가하고, 조회에 필요한 ID만 가져온다.
    // 이벤트는 "오늘 하루 숨김" 여부를 Redis에서 추가로 걸러야 하므로 type도 함께 반환한다.
    // 공지·이벤트는 관리자가 직접 등록하는 콘텐츠라 한 회원 기준 미확인 건수가 많이 쌓이지 않으므로,
    // 사각지대 없는 정확한 존재 여부 판단을 위해 페이지네이션 없이 전부 가져온다.
    @Query("SELECT p.id AS postId, p.type AS type " + VISIBLE + """
              AND (p.startAt >= :joinedAt
                   OR (p.type = com.cotato.nextstation.domain.post.enums.PostType.EVENT
                       AND (p.endAt IS NULL OR p.endAt > :now)))
              AND (p.type <> com.cotato.nextstation.domain.post.enums.PostType.NOTICE
                   OR p.endAt IS NULL OR p.endAt > :now)
              AND NOT EXISTS (
                  SELECT r.id FROM PostRead r WHERE r.member.id = :memberId AND r.post.id = p.id
              )
            """)
    List<UnreadPostView> findUnreadPosts(@Param("memberId") Long memberId,
                                         @Param("joinedAt") LocalDateTime joinedAt,
                                         @Param("now") LocalDateTime now,
                                         @Param("targets") Collection<PostTarget> targets);

    interface UnreadPostView {
        Long getPostId();

        PostType getType();
    }

    @Query("SELECT s FROM PostSection s WHERE s.post.id IN :postIds ORDER BY s.post.id, s.displayOrder")
    List<PostSection> findSections(@Param("postIds") Collection<Long> postIds);
}
