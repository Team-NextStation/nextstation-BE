package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.member.entity.Gender;
import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.repository.PostRepository.AdminPostView;
import com.cotato.nextstation.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.query.EscapeCharacter;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

// Spring Data가 메서드 이름으로 만들어내는 파생 쿼리는 실제 DB로 검증해야 컬럼/필드명 불일치를 잡을 수 있다.
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import(JpaAuditingConfig.class)
class PostRepositoryTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);
    private static final String IMAGE_URL = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/uuid.jpg";

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 1, 10, 12, 0);
    private static final PageRequest PAGE = PageRequest.of(0, 20);

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostSectionRepository postSectionRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    @DisplayName("이미지 URL을 참조하는 글이 있으면 true를 반환한다")
    void existsByImageUrl() {
        postRepository.save(Post.event(1L, "이벤트", IMAGE_URL, START_AT, END_AT,
                true, PostTarget.ALL, null, null, null));

        assertThat(postRepository.existsByImageUrl(IMAGE_URL)).isTrue();
        assertThat(postRepository.existsByImageUrl(IMAGE_URL + "-other")).isFalse();
    }

    @Test
    @DisplayName("eventId로 당첨자 발표를 조회한다")
    void findByEventIdForUpdate() {
        Post event = postRepository.save(Post.event(1L, "이벤트", IMAGE_URL, START_AT, END_AT,
                true, PostTarget.ALL, null, null, null));
        Post winner = postRepository.save(Post.winner(1L, event.getId(), "당첨자 발표", END_AT, END_AT, PostTarget.ALL));

        assertThat(postRepository.findByEventIdForUpdate(event.getId()))
                .get().extracting(Post::getId).isEqualTo(winner.getId());
        assertThat(postRepository.findByEventIdForUpdate(event.getId() + 999)).isEmpty();
    }

    @Test
    @DisplayName("요청한 종류의 글만 시작 일시 최신순으로 조회한다")
    void findAdminPosts_filtersByTypeAndSortsByStartAt() {
        // given
        Post older = savePost(PostType.NOTICE, "이전 공지", NOW.minusDays(2), null);
        Post newer = savePost(PostType.NOTICE, "최근 공지", NOW.minusDays(1), null);
        savePost(PostType.EVENT, "이벤트", NOW.minusHours(1), NOW.plusDays(1));

        // when
        List<AdminPostView> result = findAll(PostType.NOTICE, null, null);

        // then
        assertThat(result).extracting(AdminPostView::getPostId).containsExactly(newer.getId(), older.getId());
    }

    @Test
    @DisplayName("상태 필터는 시작·종료 정각의 경계까지 Post.getStatus()와 같은 결과를 낸다")
    void findAdminPosts_statusFilterMatchesGetStatus() {
        // given
        List<Post> posts = List.of(
                savePost(PostType.NOTICE, "곧 시작", NOW.plusMinutes(1), null),
                savePost(PostType.NOTICE, "지금 시작", NOW, null),
                savePost(PostType.NOTICE, "게시 중", NOW.minusDays(1), NOW.plusDays(1)),
                savePost(PostType.NOTICE, "지금 종료", NOW.minusDays(1), NOW),
                savePost(PostType.NOTICE, "이미 종료", NOW.minusDays(2), NOW.minusDays(1)));

        for (PostStatus status : PostStatus.values()) {
            // when
            List<AdminPostView> result = findAll(PostType.NOTICE, status.name(), null);

            // then
            List<Long> expected = posts.stream()
                    .filter(post -> post.getStatus(NOW) == status)
                    .map(Post::getId)
                    .toList();
            assertThat(result).extracting(AdminPostView::getPostId)
                    .as("status=%s", status)
                    .containsExactlyInAnyOrderElementsOf(expected);
        }
    }

    @Test
    @DisplayName("시작 일시가 같은 글이 있어도 커서로 넘기면 중복이나 누락 없이 이어진다")
    void findAdminPosts_cursorWithSameStartAt() {
        // given
        Post first = savePost(PostType.NOTICE, "공지1", NOW, null);
        Post second = savePost(PostType.NOTICE, "공지2", NOW, null);
        Post third = savePost(PostType.NOTICE, "공지3", NOW, null);
        Post oldest = savePost(PostType.NOTICE, "공지4", NOW.minusDays(1), null);

        // when
        List<AdminPostView> page1 = postRepository.findAdminPosts(
                PostType.NOTICE, null, null, NOW, null, null, PageRequest.of(0, 2));
        AdminPostView last = page1.get(page1.size() - 1);
        List<AdminPostView> page2 = postRepository.findAdminPosts(
                PostType.NOTICE, null, null, NOW, last.getStartAt(), last.getPostId(), PageRequest.of(0, 2));

        // then
        assertThat(page1).extracting(AdminPostView::getPostId).containsExactly(third.getId(), second.getId());
        assertThat(page2).extracting(AdminPostView::getPostId).containsExactly(first.getId(), oldest.getId());
    }

    @Test
    @DisplayName("검색어의 %와 _는 글자 그대로 제목에서 찾는다")
    void findAdminPosts_keywordEscapesWildcards() {
        // given
        Post percent = savePost(PostType.NOTICE, "최대 50% 할인", NOW, null);
        savePost(PostType.NOTICE, "최대 500원 할인", NOW, null);
        Post underscore = savePost(PostType.NOTICE, "점검_안내", NOW, null);
        savePost(PostType.NOTICE, "점검 안내", NOW, null);

        // when & then
        assertThat(findAll(PostType.NOTICE, null, EscapeCharacter.of('!').escape("50%")))
                .extracting(AdminPostView::getPostId).containsExactly(percent.getId());
        assertThat(findAll(PostType.NOTICE, null, EscapeCharacter.of('!').escape("_")))
                .extracting(AdminPostView::getPostId).containsExactly(underscore.getId());
    }

    @Test
    @DisplayName("작성자 닉네임을 함께 조회하고, 작성자 회원 정보가 없는 글도 닉네임 null로 조회한다")
    void findAdminPosts_authorNickname() {
        // given
        Member author = Member.builder().email("admin@example.com").password("password").build();
        author.completeProfile("환승이", null, Gender.UNSPECIFIED, null);
        memberRepository.save(author);
        Post withAuthor = savePost(PostType.NOTICE, "작성자 있음", NOW, null, author.getId());
        Post withoutAuthor = savePost(PostType.NOTICE, "작성자 없음", NOW.minusDays(1), null, 999L);

        // when
        List<AdminPostView> result = findAll(PostType.NOTICE, null, null);

        // then
        assertThat(result).extracting(AdminPostView::getPostId, AdminPostView::getAuthorNickname)
                .containsExactly(
                        tuple(withAuthor.getId(), "환승이"),
                        tuple(withoutAuthor.getId(), null));
    }

    @Test
    @DisplayName("미리보기는 첫 항목 본문의 앞 100자다")
    void findAdminPosts_previewIsFirstSection() {
        // given
        Post post = savePost(PostType.NOTICE, "공지", NOW, null);
        String firstContent = "가".repeat(150);
        saveSection(post, "두 번째 항목", 1);
        saveSection(post, firstContent, 0);

        // when
        AdminPostView result = findAll(PostType.NOTICE, null, null).get(0);

        // then
        assertThat(result.getPreview()).isEqualTo(firstContent.substring(0, 100));
    }

    @Test
    @DisplayName("발표 일시가 지난 당첨자 발표가 있는 이벤트만 발표 완료로 조회한다")
    void findAdminPosts_winnerAnnounced() {
        // given
        Post announced = savePost(PostType.EVENT, "발표 완료", NOW.minusDays(10), NOW.minusDays(5));
        Post reserved = savePost(PostType.EVENT, "발표 예약", NOW.minusDays(11), NOW.minusDays(5));
        Post noWinner = savePost(PostType.EVENT, "발표 없음", NOW.minusDays(12), NOW.minusDays(5));
        saveWinner(announced, NOW.minusHours(1));
        saveWinner(reserved, NOW.plusHours(1));

        // when
        List<AdminPostView> result = findAll(PostType.EVENT, null, null);

        // then
        assertThat(result).extracting(AdminPostView::getPostId, AdminPostView::getWinnerAnnounced)
                .containsExactly(
                        tuple(announced.getId(), true),
                        tuple(reserved.getId(), false),
                        tuple(noWinner.getId(), false));
    }

    @Test
    @DisplayName("팝업 후보는 게시 중이고 팝업 대상인 글만 시작 일시 최신순으로 조회한다")
    void findPopupCandidates_filtersAndSorts() {
        // given
        Post popup = savePopupNotice("팝업 공지", NOW.minusDays(1), null, PostTarget.ALL);
        savePost(PostType.NOTICE, "팝업 아님", NOW, null);
        savePopupNotice("종료됨", NOW.minusDays(5), NOW.minusDays(1), PostTarget.ALL);
        savePopupNotice("예약됨", NOW.plusDays(1), null, PostTarget.ALL);
        Post newerPopup = savePopupNotice("최신 팝업 공지", NOW.minusHours(1), null, PostTarget.ALL);

        // when
        List<Post> result = postRepository.findPopupCandidates(
                PostType.NOTICE, NOW, List.of(PostTarget.ALL, PostTarget.IOS), PAGE);

        // then
        assertThat(result).extracting(Post::getId).containsExactly(newerPopup.getId(), popup.getId());
    }

    @Test
    @DisplayName("요청 플랫폼과 ALL 대상의 팝업만 후보로 조회한다")
    void findPopupCandidates_filtersByTarget() {
        // given
        Post all = savePopupNotice("전체 대상", NOW.minusDays(1), null, PostTarget.ALL);
        Post ios = savePopupNotice("IOS 대상", NOW.minusDays(1), null, PostTarget.IOS);
        savePopupNotice("ANDROID 대상", NOW.minusDays(1), null, PostTarget.ANDROID);

        // when
        List<Post> result = postRepository.findPopupCandidates(
                PostType.NOTICE, NOW, List.of(PostTarget.ALL, PostTarget.IOS), PAGE);

        // then
        assertThat(result).extracting(Post::getId).containsExactlyInAnyOrder(all.getId(), ios.getId());
    }

    private Post savePopupNotice(String title, LocalDateTime startAt, LocalDateTime endAt, PostTarget target) {
        return postRepository.save(Post.notice(1L, title, startAt, endAt, true, target));
    }

    @Test
    @DisplayName("이벤트 ID로 해당 이벤트의 발표만 조회하고, 발표가 없으면 빈 값을 반환한다")
    void findByEventId() {
        // given
        Post event = savePost(PostType.EVENT, "발표 예약", NOW.minusDays(10), NOW.minusDays(5));
        Post otherEvent = savePost(PostType.EVENT, "다른 이벤트", NOW.minusDays(11), NOW.minusDays(5));
        Post noWinner = savePost(PostType.EVENT, "발표 없음", NOW.minusDays(12), NOW.minusDays(5));
        saveWinner(event, LocalDateTime.now().plusYears(1));
        saveWinner(otherEvent, NOW);

        // when & then
        assertThat(postRepository.findByEventId(event.getId()))
                .get().extracting(Post::getEventId, Post::getType)
                .containsExactly(event.getId(), PostType.WINNER);
        assertThat(postRepository.findByEventId(noWinner.getId())).isEmpty();
    }

    private List<AdminPostView> findAll(PostType type, String status, String keyword) {
        return postRepository.findAdminPosts(type, status, keyword, NOW, null, null, PAGE);
    }

    private Post savePost(PostType type, String title, LocalDateTime startAt, LocalDateTime endAt) {
        return savePost(type, title, startAt, endAt, 1L);
    }

    // 이벤트와 당첨자 발표는 생성 메서드가 아직 없어 공지를 만든 뒤 종류만 바꾼다.
    private Post savePost(PostType type, String title, LocalDateTime startAt, LocalDateTime endAt, Long authorId) {
        Post post = Post.notice(authorId, title, startAt, endAt, false, PostTarget.ALL);
        ReflectionTestUtils.setField(post, "type", type);
        return postRepository.save(post);
    }

    private void saveWinner(Post event, LocalDateTime announceAt) {
        Post winner = Post.notice(1L, "당첨자 발표", announceAt, null, false, PostTarget.ALL);
        ReflectionTestUtils.setField(winner, "type", PostType.WINNER);
        ReflectionTestUtils.setField(winner, "eventId", event.getId());
        postRepository.save(winner);
    }

    private void saveSection(Post post, String content, int displayOrder) {
        postSectionRepository.save(PostSection.builder()
                .post(post).content(content).displayOrder(displayOrder)
                .build());
    }
}
