package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.converter.UserPostConverter;
import com.cotato.nextstation.domain.post.dto.response.UserPostListResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostPlatform;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.repository.UserPostQueryRepository.UnreadPostView;
import com.cotato.nextstation.domain.post.service.command.PostReadCommandService;
import com.cotato.nextstation.domain.post.service.query.UserPostQueryService;
import com.cotato.nextstation.domain.post.service.query.PostReadPolicy;
import com.cotato.nextstation.global.exception.CustomException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import({UserPostQueryService.class, UserPostConverter.class, PostReadCommandService.class})
class UserPostQueryRepositoryTest {

    @Autowired private MemberRepository members;
    @Autowired private PostRepository posts;
    @Autowired private PostReadRepository reads;
    @Autowired private PostSectionRepository sections;
    @Autowired private UserPostQueryService query;
    @Autowired private UserPostQueryRepository userPostQueryRepository;
    @Autowired private PostReadCommandService command;
    @Autowired private EntityManager entityManager;
    @MockitoBean private EventHideRepository eventHideRepository;

    private final LocalDateTime now = LocalDateTime.now().withNano(0);

    @Test
    void unreadIgnoresOldExpiredScheduledDeletedAndOtherPlatformPosts() {
        Member member = member(now.minusDays(5));
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        notice("before signup", now.minusDays(10), null, PostTarget.ALL);
        notice("expired notice", now.minusDays(4), now.minusDays(2), PostTarget.ALL);
        notice("scheduled notice", now.plusDays(1), null, PostTarget.ALL);
        notice("Android only", now.minusDays(1), null, PostTarget.ANDROID);
        Post deleted = notice("deleted", now.minusDays(1), null, PostTarget.ALL);
        posts.delete(deleted);
        posts.flush();

        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        assertThat(query.getUnread(member.getId(), PostPlatform.WEB).hasUnread()).isFalse();
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isTrue();
        assertThat(reads.count()).isZero();
        assertUnreadMatchesList(member, PostPlatform.IOS);
        assertUnreadMatchesList(member, PostPlatform.ANDROID);
        assertUnreadMatchesList(member, PostPlatform.WEB);
    }

    @Test
    void unreadIncludesActiveEventBeforeSignupUntilReadOnItsTargetPlatform() {
        Member member = member(now.minusDays(5));
        Post active = event(now.minusDays(8), now.plusDays(2), PostTarget.ANDROID);
        Post ended = event(now.minusDays(10), now.minusDays(8), PostTarget.ALL);
        notice("before signup", now.minusDays(9), null, PostTarget.ALL);
        winner(ended, now.minusDays(7));

        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isTrue();
        assertThat(query.getPost(member.getId(), active.getId(), PostPlatform.ANDROID).isRead()).isFalse();
        assertThat(query.getPost(member.getId(), ended.getId(), PostPlatform.ANDROID).isRead()).isTrue();
        assertUnreadMatchesList(member, PostPlatform.IOS);
        assertUnreadMatchesList(member, PostPlatform.ANDROID);
        assertThat(reads.count()).isZero();

        command.markAsRead(member.getId(), active.getId(), PostPlatform.ANDROID);
        assertThat(query.getPost(member.getId(), active.getId(), PostPlatform.ANDROID).isRead()).isTrue();
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isFalse();
        assertUnreadMatchesList(member, PostPlatform.ANDROID);
    }

    @Test
    void unreadChangesOnlyAfterAllVisibleUnreadPostsAreReadAndIsMemberSpecific() {
        Member member = member(now.minusDays(30));
        Member other = member(now.minusDays(30));
        Post first = notice("first", now.minusDays(2), null, PostTarget.ALL);
        Post second = notice("second", now.minusDays(1), null, PostTarget.ALL);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isTrue();
        assertThat(reads.count()).isZero();
        command.markAsRead(member.getId(), first.getId(), PostPlatform.IOS);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isTrue();
        command.markAsRead(member.getId(), second.getId(), PostPlatform.IOS);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        assertThat(query.getUnread(other.getId(), PostPlatform.IOS).hasUnread()).isTrue();
        assertThat(reads.count()).isEqualTo(2);
        assertUnreadMatchesList(member, PostPlatform.IOS);
        assertUnreadMatchesList(other, PostPlatform.IOS);
    }

    @Test
    void unreadKeepsEndedEventAndPublishedWinnerSeparateAndInheritsEventPlatform() {
        Member member = member(now.minusDays(30));
        Post event = event(now.minusDays(8), now.minusDays(4), PostTarget.ANDROID);
        Post winner = winner(event, now.minusDays(2));
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        assertThat(query.getUnread(member.getId(), PostPlatform.WEB).hasUnread()).isFalse();
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isTrue();
        command.markAsRead(member.getId(), event.getId(), PostPlatform.ANDROID);
        // Reading the original event must not mark the announcement as read.
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isTrue();
        assertUnreadMatchesList(member, PostPlatform.ANDROID);
        command.markAsRead(member.getId(), winner.getId(), PostPlatform.ANDROID);
        assertThat(query.getUnread(member.getId(), PostPlatform.ANDROID).hasUnread()).isFalse();
        assertUnreadMatchesList(member, PostPlatform.ANDROID);
    }

    @Test
    void unreadExcludesScheduledWinnerAfterOriginalEventIsRead() {
        Member member = member(now.minusDays(30));
        Post event = event(now.minusDays(8), now.minusDays(4), PostTarget.ALL);
        winner(event, now.plusDays(1));
        command.markAsRead(member.getId(), event.getId(), PostPlatform.IOS);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
        assertUnreadMatchesList(member, PostPlatform.IOS);
    }

    @Test
    void unreadQueryMatchesReadPolicyAtExactPublicationAndExpiryBoundaries() {
        LocalDateTime joinedAt = now.minusDays(5);
        Member member = member(joinedAt);
        Post atSignup = notice("at signup", joinedAt, null, PostTarget.ALL);
        Post atExpiry = notice("at expiry", now.minusDays(2), now, PostTarget.ALL);
        Post atPublication = notice("at publication", now, null, PostTarget.ALL);
        Post endedEvent = event(now.minusDays(3), now, PostTarget.ALL);
        Post oldActiveEvent = event(joinedAt.minusDays(1), now.plusDays(1), PostTarget.ALL);
        Post oldEndedEvent = event(joinedAt.minusDays(2), now, PostTarget.ALL);

        List<Long> unread = userPostQueryRepository.findUnreadPosts(member.getId(), joinedAt, now,
                List.of(PostTarget.ALL, PostTarget.IOS))
                .stream().map(UnreadPostView::getPostId).toList();
        List<Long> expected = List.of(atSignup, atExpiry, atPublication, endedEvent, oldActiveEvent, oldEndedEvent).stream()
                .filter(p -> !PostReadPolicy.isRead(p.getId(), p.getType(), p.getStartAt(), p.getEndAt(),
                        joinedAt, now, Set.of()))
                .map(Post::getId).toList();
        assertThat(unread).containsExactlyInAnyOrderElementsOf(expected);
        assertThat(unread).containsExactlyInAnyOrder(atSignup.getId(), atPublication.getId(), endedEvent.getId(),
                oldActiveEvent.getId());
    }

    @Test
    void unreadExcludesEventHiddenTodayButNotOtherUnreadPosts() {
        Member member = member(now.minusDays(5));
        Post activeEvent = event(now.minusDays(1), now.plusDays(1), PostTarget.ALL);
        given(eventHideRepository.isHiddenToday(member.getId(), activeEvent.getId())).willReturn(true);

        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();

        Post notice = notice("notice", now.minusDays(1), null, PostTarget.ALL);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isTrue();
        command.markAsRead(member.getId(), notice.getId(), PostPlatform.IOS);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
    }

    @Test
    @DisplayName("최신 이벤트들이 전부 오늘 숨김이어도, 그보다 오래된 미확인 공지를 놓치지 않는다")
    void unreadDoesNotMissOlderUnreadPostBehindManyHiddenEvents() {
        Member member = member(now.minusDays(30));
        Post oldUnreadNotice = notice("old notice", now.minusDays(10), null, PostTarget.ALL);
        List<Long> hiddenEventIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Post hiddenEvent = event(now.minusDays(i + 1), now.plusDays(1), PostTarget.ALL);
            hiddenEventIds.add(hiddenEvent.getId());
            given(eventHideRepository.isHiddenToday(member.getId(), hiddenEvent.getId())).willReturn(true);
        }

        // LIMIT이 부활해도 hasUnread()만으로는 공지가 우연히 포함돼 통과할 수 있으므로,
        // 리포지토리가 숨김 이벤트까지 포함한 전체 후보를 빠짐없이 반환하는지 직접 확인한다.
        List<Long> candidateIds = userPostQueryRepository.findUnreadPosts(
                        member.getId(), member.getCreatedAt(), now, List.of(PostTarget.ALL, PostTarget.IOS))
                .stream().map(UnreadPostView::getPostId).toList();
        List<Long> expectedIds = new ArrayList<>(hiddenEventIds);
        expectedIds.add(oldUnreadNotice.getId());
        assertThat(candidateIds).containsExactlyInAnyOrderElementsOf(expectedIds);

        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isTrue();

        command.markAsRead(member.getId(), oldUnreadNotice.getId(), PostPlatform.IOS);
        assertThat(query.getUnread(member.getId(), PostPlatform.IOS).hasUnread()).isFalse();
    }

    @Test
    void unreadRejectsMissingAndWithdrawnMembers() {
        Member member = member(now.minusDays(30));
        member.withdraw();
        members.saveAndFlush(member);
        assertThatThrownBy(() -> query.getUnread(member.getId(), PostPlatform.IOS))
                .isInstanceOf(CustomException.class);
        assertThatThrownBy(() -> query.getUnread(Long.MAX_VALUE, PostPlatform.IOS))
                .isInstanceOf(CustomException.class);
    }

    private void assertUnreadMatchesList(Member member, PostPlatform platform) {
        boolean anyUnread = query.getPosts(member.getId(), platform, null, 50).posts().stream()
                .anyMatch(post -> !post.isRead());
        assertThat(query.getUnread(member.getId(), platform).hasUnread()).isEqualTo(anyUnread);
    }

    @Test
    void listFiltersPlatformsAndSchedulesAndKeepsEndedPosts() {
        Member member = member(now.minusDays(30));
        Post expired = notice("expired", now.minusDays(8), now.minusDays(2), PostTarget.ALL);
        Post event = event(now.minusDays(7), now.minusDays(3), PostTarget.ANDROID);
        Post winner = winner(event, now.minusDays(1));
        Post ios = notice("ios", now.minusDays(2), null, PostTarget.IOS);
        notice("scheduled", now.plusDays(1), null, PostTarget.ALL);
        Post removed = notice("deleted", now.minusDays(4), null, PostTarget.ALL);
        posts.delete(removed);
        posts.flush();

        assertThat(query.getPosts(member.getId(), PostPlatform.IOS, null, 10).posts())
                .extracting(UserPostListResponse.Item::postId).containsExactly(ios.getId(), expired.getId());
        assertThat(query.getPosts(member.getId(), PostPlatform.ANDROID, null, 10).posts())
                .extracting(UserPostListResponse.Item::postId).containsExactly(winner.getId(), event.getId(), expired.getId());
        assertThat(query.getPosts(member.getId(), PostPlatform.WEB, null, 10).posts())
                .extracting(UserPostListResponse.Item::postId).containsExactly(expired.getId());
        assertThatThrownBy(() -> query.getPost(member.getId(), winner.getId(), PostPlatform.IOS))
                .isInstanceOf(CustomException.class);
        assertThatThrownBy(() -> command.markAsRead(member.getId(), winner.getId(), PostPlatform.IOS))
                .isInstanceOf(CustomException.class);
        assertThat(reads.count()).isZero();
    }

    @Test
    void cursorUsesIdToBreakEqualPublicationTimes() {
        Member member = member(now.minusDays(10));
        Post a = notice("a", now.minusDays(2), null, PostTarget.ALL);
        Post b = notice("b", now.minusDays(2), null, PostTarget.ALL);
        Post c = notice("c", now.minusDays(1), null, PostTarget.ALL);
        var first = query.getPosts(member.getId(), PostPlatform.IOS, null, 2);
        assertThat(first.posts()).extracting(UserPostListResponse.Item::postId).containsExactly(c.getId(), b.getId());
        assertThat(first.hasNext()).isTrue();
        var second = query.getPosts(member.getId(), PostPlatform.IOS, first.nextCursor(), 2);
        assertThat(second.posts()).extracting(UserPostListResponse.Item::postId).containsExactly(a.getId());
        assertThat(second.hasNext()).isFalse();
        assertThat(second.nextCursor()).isNull();
        assertThatThrownBy(() -> query.getPosts(member.getId(), PostPlatform.IOS, null, 0))
                .isInstanceOf(CustomException.class);
        assertThatThrownBy(() -> query.getPosts(member.getId(), PostPlatform.IOS, "bnVsbA", 10))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void detailIncludesPublishedWinnerAndOrderedSectionsWithoutMarkingRead() {
        Member member = member(now.minusDays(30));
        Post event = event(now.minusDays(8), now.minusDays(4), PostTarget.IOS);
        Post winner = winner(event, now.minusDays(2));
        section(event, 1);
        section(event, 0);
        section(winner, 0);
        entityManager.clear();

        var detail = query.getPost(member.getId(), winner.getId(), PostPlatform.IOS);
        assertThat(detail.postId()).isEqualTo(event.getId());
        assertThat(detail.status()).isEqualTo(PostStatus.ENDED);
        assertThat(detail.canParticipate()).isFalse();
        assertThat(detail.sections()).extracting(s -> s.displayOrder()).containsExactly(0, 1);
        assertThat(detail.winner().postId()).isEqualTo(winner.getId());
        assertThat(detail.winner().isRead()).isFalse();
        assertThat(detail.isRead()).isFalse();
        assertThat(reads.count()).isZero();
        command.markAsRead(member.getId(), winner.getId(), PostPlatform.IOS);
        var updated = query.getPost(member.getId(), event.getId(), PostPlatform.IOS);
        assertThat(updated.isRead()).isFalse();
        assertThat(updated.winner().isRead()).isTrue();
        var list = query.getPosts(member.getId(), PostPlatform.IOS, null, 10);
        assertThat(list.posts()).extracting(UserPostListResponse.Item::isRead).containsExactly(true, false);
        assertThat(list.posts().get(0).eventTitle()).isEqualTo(event.getTitle());
    }

    @Test
    void scheduledWinnerIsNotExposedAndAnActiveEventCanBeJoined() {
        Member member = member(now.minusDays(30));
        Post event = event(now.minusDays(1), now.plusDays(1), PostTarget.ALL);
        Post winner = winner(event, now.plusDays(2));
        var detail = query.getPost(member.getId(), event.getId(), PostPlatform.WEB);
        assertThat(detail.winner()).isNull();
        assertThat(detail.status()).isEqualTo(PostStatus.PUBLISHED);
        assertThat(detail.canParticipate()).isTrue();
        assertThatThrownBy(() -> query.getPost(member.getId(), winner.getId(), PostPlatform.WEB))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void readStateUsesMembershipDateExpiryAndExplicitRecordsPerMember() {
        Member member = member(now.minusDays(5));
        Member other = member(now.minusDays(30));
        Post old = notice("old", now.minusDays(10), null, PostTarget.ALL);
        Post ended = notice("ended", now.minusDays(4), now.minusDays(2), PostTarget.ALL);
        Post fresh = notice("fresh", now.minusDays(1), null, PostTarget.ALL);
        assertThat(query.getPosts(member.getId(), PostPlatform.IOS, null, 10).posts())
                .extracting(UserPostListResponse.Item::isRead).containsExactly(false, true, true);
        assertThat(query.getPost(member.getId(), old.getId(), PostPlatform.IOS).isRead()).isTrue();
        assertThat(query.getPost(member.getId(), ended.getId(), PostPlatform.IOS).isRead()).isTrue();
        assertThat(reads.count()).isZero();
        command.markAsRead(member.getId(), fresh.getId(), PostPlatform.IOS);
        assertThat(query.getPost(member.getId(), fresh.getId(), PostPlatform.IOS).isRead()).isTrue();
        assertThat(query.getPost(other.getId(), fresh.getId(), PostPlatform.IOS).isRead()).isFalse();
    }

    private Member member(LocalDateTime joinedAt) {
        Member member = Member.builder().email(UUID.randomUUID() + "@example.com").password("password").build();
        audit(member, joinedAt);
        Member saved = members.saveAndFlush(member);
        // JPA auditing may replace the fixture's timestamps on persist. Set the historical
        // signup date in the test database and reload it before exercising read policy.
        entityManager.createNativeQuery("UPDATE member SET created_at = :joinedAt, updated_at = :joinedAt WHERE id = :id")
                .setParameter("joinedAt", joinedAt)
                .setParameter("id", saved.getId())
                .executeUpdate();
        entityManager.refresh(saved);
        assertThat(saved.getCreatedAt()).isEqualTo(joinedAt);
        return saved;
    }

    private Post notice(String title, LocalDateTime start, LocalDateTime end, PostTarget target) {
        return save(Post.notice(99L, title, start, end, true, target));
    }

    private Post event(LocalDateTime start, LocalDateTime end, PostTarget target) {
        return save(Post.event(99L, "event", "https://example.com/event.png", start, end, true, target,
                ActionType.JOURNAL_WRITE, "join", null));
    }

    private Post winner(Post event, LocalDateTime start) {
        // The admin winner factory is developed separately; use the common entity fields as a fixture.
        Post winner = Post.notice(99L, "winner", start, null, false, PostTarget.ALL);
        ReflectionTestUtils.setField(winner, "type", PostType.WINNER);
        ReflectionTestUtils.setField(winner, "eventId", event.getId());
        return save(winner);
    }

    private Post save(Post post) {
        audit(post, now);
        return posts.saveAndFlush(post);
    }

    private void section(Post post, int order) {
        PostSection section = PostSection.builder().post(post).content("section " + order).displayOrder(order).build();
        audit(section, now);
        sections.saveAndFlush(section);
    }

    private void audit(Object entity, LocalDateTime time) {
        ReflectionTestUtils.setField(entity, "createdAt", time);
        ReflectionTestUtils.setField(entity, "updatedAt", time);
    }
}
