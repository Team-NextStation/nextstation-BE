package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostRead;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.service.command.PostReadCommandService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import(PostReadCommandService.class)
class PostReadRepositoryTest {

    @Autowired private PostReadRepository postReadRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private PostReadCommandService service;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    @DisplayName("복합 유니크 제약으로 같은 회원의 동일 게시글 기록을 두 번 저장할 수 없다")
    void uniqueMemberPost() {
        Member member = saveMember();
        Post post = savePost();
        postReadRepository.saveAndFlush(PostRead.of(member, post, LocalDateTime.now()));

        assertThatThrownBy(() -> postReadRepository.saveAndFlush(PostRead.of(member, post, LocalDateTime.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("게시글 또는 회원 삭제 시 연결된 읽음 기록만 DB에서 자동 삭제한다")
    void databaseCascade() {
        Member first = saveMember();
        Member second = saveMember();
        Post a = savePost();
        Post b = savePost();
        PostRead firstA = postReadRepository.save(PostRead.of(first, a, LocalDateTime.now()));
        PostRead firstB = postReadRepository.save(PostRead.of(first, b, LocalDateTime.now()));
        PostRead secondB = postReadRepository.save(PostRead.of(second, b, LocalDateTime.now()));
        postReadRepository.flush();
        entityManager.clear();

        entityManager.createNativeQuery("DELETE FROM post WHERE id = :id")
                .setParameter("id", a.getId()).executeUpdate();
        entityManager.clear();

        assertThat(postReadRepository.findById(firstA.getId())).isEmpty();
        assertThat(postReadRepository.findById(firstB.getId())).isPresent();
        assertThat(postReadRepository.findById(secondB.getId())).isPresent();

        entityManager.createNativeQuery("DELETE FROM member WHERE id = :id")
                .setParameter("id", first.getId()).executeUpdate();
        entityManager.clear();

        assertThat(postReadRepository.findById(firstB.getId())).isEmpty();
        assertThat(postReadRepository.findById(secondB.getId())).isPresent();
        assertThat(postRepository.findById(b.getId())).isPresent();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("동일 회원의 동시 읽음 요청이 모두 성공하고 최초 읽음 기록 한 건만 남는다")
    void concurrentRead() throws Exception {
        Member member = saveMember();
        Post post = savePost();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        CompletableFuture<Integer> secondSession = new CompletableFuture<>();
        try {
            Future<?> second = transaction.execute(status -> {
                // Keep the first successful read uncommitted, including its member row lock.
                service.markAsRead(member.getId(), post.getId(), PostPlatform.IOS);
                int firstSessionId = sessionId();

                Future<?> request = pool.submit(() -> transaction.executeWithoutResult(secondStatus -> {
                    jdbcTemplate.execute("SET LOCK_TIMEOUT 10000");
                    secondSession.complete(sessionId());
                    service.markAsRead(member.getId(), post.getId(), PostPlatform.IOS);
                }));

                int secondSessionId = secondSession.orTimeout(5, TimeUnit.SECONDS).join();
                // Observe the actual blocked SELECT, not merely whether the worker is running.
                assertThat(awaitMemberLock(firstSessionId, secondSessionId))
                        .as("second request waits for the first transaction's member lock")
                        .isTrue();
                return request;
            }); // Commit releases the member lock before waiting for the second request.
            second.get(15, TimeUnit.SECONDS);
            assertThat(postReadRepository.findAll())
                    .filteredOn(r -> r.getMember().getId().equals(member.getId())
                            && r.getPost().getId().equals(post.getId()))
                    .hasSize(1);
            PostRead record = postReadRepository.findAll().stream()
                    .filter(r -> r.getMember().getId().equals(member.getId())
                            && r.getPost().getId().equals(post.getId()))
                    .findFirst().orElseThrow();
            service.markAsRead(member.getId(), post.getId(), PostPlatform.IOS);
            assertThat(postReadRepository.findById(record.getId()).orElseThrow().getReadAt())
                    .isEqualTo(record.getReadAt());
        } finally {
            pool.shutdownNow();
            assertThat(pool.awaitTermination(15, TimeUnit.SECONDS)).isTrue();
            postRepository.deleteById(post.getId());
            memberRepository.deleteById(member.getId());
        }
    }

    private int sessionId() {
        return jdbcTemplate.queryForObject("SELECT SESSION_ID()", Integer.class);
    }

    private boolean awaitMemberLock(int blockerId, int blockedId) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        do {
            Integer blocked = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*)
                    FROM INFORMATION_SCHEMA.SESSIONS
                    WHERE SESSION_ID = ? AND BLOCKER_ID = ?
                      AND LOWER(EXECUTING_STATEMENT) LIKE '%from member %'
                      AND LOWER(EXECUTING_STATEMENT) LIKE '%for update%'
                    """, Integer.class, blockedId, blockerId);
            if (Integer.valueOf(1).equals(blocked)) {
                return true;
            }
            // Poll H2's lock metadata; elapsed time alone is never treated as evidence.
            LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(10));
        } while (System.nanoTime() < deadline);
        return false;
    }

    private Member saveMember() {
        Member member = Member.builder().email(UUID.randomUUID() + "@example.com").password("password").build();
        setAuditFields(member);
        return memberRepository.saveAndFlush(member);
    }

    private Post savePost() {
        Post post = Post.notice(99L, "notice", LocalDateTime.now().minusDays(1), null, true, PostTarget.ALL);
        setAuditFields(post);
        return postRepository.saveAndFlush(post);
    }

    private void setAuditFields(Object entity) {
        LocalDateTime now = LocalDateTime.now();
        ReflectionTestUtils.setField(entity, "createdAt", now);
        ReflectionTestUtils.setField(entity, "updatedAt", now);
    }
}
