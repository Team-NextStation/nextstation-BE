package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * 홈 진입 팝업 후보. 게시 중(PUBLISHED)이고 isPopup=true인 글을 최신 게시 순으로 가져온다.
     * <p>
     * 읽음(공지)·오늘 숨김(이벤트) 여부는 회원별로 달라 쿼리에서 거르지 않고 호출부가 가져온 뒤 확인한다.
     * 공지는 최신 1건만 받아 그 1건이 읽음이면 더 오래된 글로 대체하지 않고, 이벤트는 서로 다른 캠페인이
     * 동시에 진행될 수 있어 최신 2건을 받아 숨기지 않은 것을 전부 보여준다 (자세한 이유는
     * {@link com.cotato.nextstation.domain.post.service.query.PostPopupQueryService} 참고).
     */
    @Query("SELECT p FROM Post p " +
            "WHERE p.type = :type AND p.isPopup = true " +
            "AND p.startAt <= :now AND (p.endAt IS NULL OR p.endAt > :now) " +
            "AND p.target IN :targets " +
            "ORDER BY p.startAt DESC, p.id DESC")
    List<Post> findPopupCandidates(@Param("type") PostType type,
                                   @Param("now") LocalDateTime now,
                                   @Param("targets") Collection<PostTarget> targets,
                                   Pageable pageable);

    // 게시글 삭제/수정과 읽음 기록 생성을 동기화하되 다른 회원의 읽음은 허용한다.
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT p FROM Post p WHERE p.id = :postId")
    Optional<Post> findByIdForRead(@Param("postId") Long postId);

    // 같은 글의 삭제가 다른 수정·삭제와 겹치면 이미 삭제된 글을 변경하다 500이 발생하므로 글 단위로 한 번에 하나씩 처리한다.
    // 잠금을 기다린 요청은 빈 결과를 받아 404로 처리된다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.id = :postId")
    Optional<Post> findByIdForUpdate(@Param("postId") Long postId);

    /**
     * 관리자 공지/이벤트 목록. 시작 일시 최신순이며, 시작 일시가 같으면 id로 순서를 고정해 커서가 중복·누락 없이 이어진다.
     * <p>
     * 상태 조건은 {@code PostStatus.of()}와 같은 경계를 쓴다. 상태를 조회 후에 거르면 페이지 크기가 맞지 않으므로 쿼리에서 거른다.
     * 작성자 행은 탈퇴 유예가 끝나면 삭제되므로 LEFT JOIN으로 글을 유지하고, 발표 글은 이벤트당 1건(uk_post_event)이라 행이 늘지 않는다.
     * 카드에는 한 줄만 표시되므로 첫 항목 본문은 앞 100자만 가져온다.
     */
    @Query("SELECT p.id AS postId, p.type AS type, p.title AS title, SUBSTRING(s.content, 1, 100) AS preview, " +
            "p.imageUrl AS imageUrl, p.startAt AS startAt, p.endAt AS endAt, p.target AS target, " +
            "mem.nickname AS authorNickname, CASE WHEN w.id IS NULL THEN false ELSE true END AS winnerAnnounced " +
            "FROM Post p " +
            "LEFT JOIN Member mem ON mem.id = p.authorId " +
            "LEFT JOIN PostSection s ON s.post.id = p.id AND s.displayOrder = 0 " +
            "LEFT JOIN Post w ON w.eventId = p.id " +
            "     AND w.type = com.cotato.nextstation.domain.post.enums.PostType.WINNER AND w.startAt <= :now " +
            "WHERE p.type = :type " +
            "AND (:status IS NULL " +
            "     OR (:status = 'SCHEDULED' AND p.startAt > :now) " +
            "     OR (:status = 'PUBLISHED' AND p.startAt <= :now AND (p.endAt IS NULL OR p.endAt > :now)) " +
            "     OR (:status = 'ENDED' AND p.endAt <= :now)) " +
            "AND (:keyword IS NULL OR p.title LIKE CONCAT('%', :keyword, '%') ESCAPE '!') " +
            "AND (:cursorStartAt IS NULL OR p.startAt < :cursorStartAt " +
            "     OR (p.startAt = :cursorStartAt AND p.id < :cursorId)) " +
            "ORDER BY p.startAt DESC, p.id DESC")
    List<AdminPostView> findAdminPosts(@Param("type") PostType type,
                                       @Param("status") String status,
                                       @Param("keyword") String keyword,
                                       @Param("now") LocalDateTime now,
                                       @Param("cursorStartAt") LocalDateTime cursorStartAt,
                                       @Param("cursorId") Long cursorId,
                                       Pageable pageable);

    interface AdminPostView {
        Long getPostId();

        PostType getType();

        String getTitle();

        String getPreview();

        String getImageUrl();

        LocalDateTime getStartAt();

        LocalDateTime getEndAt();

        PostTarget getTarget();

        String getAuthorNickname();

        Boolean getWinnerAnnounced();
    }
    boolean existsByImageUrl(String imageUrl);

    // 이벤트에 등록된 당첨자 발표. 발표 일시와 무관하게 조회하므로 관리자 화면에서만 사용한다.
    Optional<Post> findByEventId(Long eventId);

    // 당첨자 발표는 eventId로만 조회되므로(자신의 postId를 클라이언트가 모름) 수정·삭제 전에 이 쿼리로 잠근다.
    // 존재 여부 확인에도 이 잠금 조회를 쓴다 — 일반 조회는 REPEATABLE READ 스냅샷에 갇혀 최신 커밋을 놓칠 수 있다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.eventId = :eventId")
    Optional<Post> findByEventIdForUpdate(@Param("eventId") Long eventId);
}
