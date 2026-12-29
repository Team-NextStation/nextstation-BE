package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.converter.AdminPostConverter;
import com.cotato.nextstation.domain.post.dto.response.AdminPostCardResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.AdminPostListResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostRepository.AdminPostView;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import com.cotato.nextstation.global.util.CursorData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AdminPostQueryServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long AUTHOR_ID = 2L;
    private static final Long POST_ID = 10L;
    private static final Long WINNER_ID = 11L;
    private static final LocalDateTime START_AT = LocalDateTime.now().minusDays(1);
    private static final LocalDateTime END_AT = LocalDateTime.now().plusDays(1);

    @InjectMocks
    private AdminPostQueryService adminPostQueryService;

    @Mock
    private AdminGuard adminGuard;

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostSectionRepository postSectionRepository;

    @Mock
    private MemberRepository memberRepository;

    @Spy
    private AdminPostConverter adminPostConverter;

    @Test
    @DisplayName("공지를 조회하면 상태, 항목, 작성자 닉네임을 함께 반환하고 이벤트 전용 값은 null이다")
    void getPostDetail_notice() {
        // given
        Post post = post(PostType.NOTICE);
        Member author = Member.builder().build();
        ReflectionTestUtils.setField(author, "nickname", "환승이");
        given(postRepository.findById(POST_ID)).willReturn(Optional.of(post));
        given(postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(POST_ID)).willReturn(List.of(
                section(post, "소제목", "첫 번째 본문", 0),
                section(post, null, "두 번째 본문", 1)));
        given(memberRepository.findById(AUTHOR_ID)).willReturn(Optional.of(author));

        // when
        AdminPostDetailResponse response = adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID);

        // then
        assertThat(response).isEqualTo(new AdminPostDetailResponse(
                POST_ID, PostType.NOTICE, PostStatus.PUBLISHED, "제목",
                List.of(new PostSectionResponse("소제목", "첫 번째 본문"), new PostSectionResponse(null, "두 번째 본문")),
                PostTarget.IOS, START_AT, END_AT, true, null, null, null, null, "환승이", null));
        verify(postRepository, never()).findByEventId(any());
    }

    @Test
    @DisplayName("이벤트를 조회하면 이미지와 참여 버튼 정보를 반환한다")
    void getPostDetail_event() {
        // given
        Post post = post(PostType.EVENT);
        ReflectionTestUtils.setField(post, "imageUrl", "https://example.com/event.png");
        ReflectionTestUtils.setField(post, "actionType", ActionType.EXTERNAL_LINK);
        ReflectionTestUtils.setField(post, "actionLabel", "참여하기");
        ReflectionTestUtils.setField(post, "actionUrl", "https://example.com/form");
        given(postRepository.findById(POST_ID)).willReturn(Optional.of(post));

        // when
        AdminPostDetailResponse response = adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID);

        // then
        assertThat(response.type()).isEqualTo(PostType.EVENT);
        assertThat(response.imageUrl()).isEqualTo("https://example.com/event.png");
        assertThat(response.actionType()).isEqualTo(ActionType.EXTERNAL_LINK);
        assertThat(response.actionLabel()).isEqualTo("참여하기");
        assertThat(response.actionUrl()).isEqualTo("https://example.com/form");
        assertThat(response.winner()).isNull();
    }

    @ParameterizedTest(name = "발표 일시가 현재 기준 {0}일")
    @ValueSource(longs = {-1, 1})
    @DisplayName("당첨자 발표가 등록된 이벤트를 조회하면 공개된 발표와 예약 발표 모두 발표 내용을 반환한다")
    void getPostDetail_eventWithWinner(long daysFromNow) {
        // given
        LocalDateTime announceAt = LocalDateTime.now().plusDays(daysFromNow);
        Post event = post(PostType.EVENT);
        Post winner = Post.winner(AUTHOR_ID, POST_ID, "당첨자 발표", announceAt, announceAt, PostTarget.IOS);
        ReflectionTestUtils.setField(winner, "id", WINNER_ID);
        given(postRepository.findById(POST_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventId(POST_ID)).willReturn(Optional.of(winner));
        given(postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(POST_ID))
                .willReturn(List.of(section(event, null, "이벤트 본문", 0)));
        given(postSectionRepository.findAllByPostIdOrderByDisplayOrderAsc(WINNER_ID))
                .willReturn(List.of(section(winner, null, "당첨을 축하드려요!", 0)));

        // when
        AdminPostDetailResponse response = adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID);

        // then
        assertThat(response.sections()).containsExactly(new PostSectionResponse(null, "이벤트 본문"));
        assertThat(response.winner())
                .isEqualTo(new AdminPostDetailResponse.Winner("당첨자 발표", "당첨을 축하드려요!", announceAt));
    }

    @Test
    @DisplayName("작성자의 회원 정보가 삭제됐으면 닉네임을 null로 반환한다")
    void getPostDetail_authorDeleted() {
        // given
        given(postRepository.findById(POST_ID)).willReturn(Optional.of(post(PostType.NOTICE)));
        given(memberRepository.findById(AUTHOR_ID)).willReturn(Optional.empty());

        // when
        AdminPostDetailResponse response = adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID);

        // then
        assertThat(response.postId()).isEqualTo(POST_ID);
        assertThat(response.authorNickname()).isNull();
    }

    @Test
    @DisplayName("존재하지 않는 글을 조회하면 예외가 발생한다")
    void getPostDetail_notFound() {
        // given
        given(postRepository.findById(POST_ID)).willReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", PostErrorCode.POST_NOT_FOUND);
    }

    @Test
    @DisplayName("당첨자 발표 글을 조회하면 예외가 발생한다")
    void getPostDetail_winner() {
        // given
        given(postRepository.findById(POST_ID)).willReturn(Optional.of(post(PostType.WINNER)));

        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", PostErrorCode.POST_NOT_FOUND);
    }

    @Test
    @DisplayName("관리자가 아니면 글을 조회하지 않고 예외가 발생한다")
    void getPostDetail_forbidden() {
        // given
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN)).given(adminGuard).requireAdmin(ADMIN_ID);

        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPostDetail(ADMIN_ID, POST_ID))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", GlobalErrorCode.FORBIDDEN);
        verifyNoInteractions(postRepository, postSectionRepository, memberRepository);
    }

    @Test
    @DisplayName("목록을 조회하면 한 건 더 조회해 다음 페이지 여부를 판단하고 마지막 글로 커서를 만든다")
    void getPosts_hasNext() {
        // given
        given(postRepository.findAdminPosts(eq(PostType.NOTICE), isNull(), isNull(), any(LocalDateTime.class),
                isNull(), isNull(), eq(PageRequest.of(0, 3))))
                .willReturn(List.of(view(3L, START_AT), view(2L, START_AT), view(1L, START_AT.minusDays(1))));

        // when
        AdminPostListResponse response = adminPostQueryService.getPosts(ADMIN_ID, PostType.NOTICE, null, null, null, 2);

        // then
        assertThat(response.posts()).extracting(AdminPostCardResponse::postId).containsExactly(3L, 2L);
        assertThat(response.hasNext()).isTrue();
        assertThat(CursorData.decode(response.nextCursor())).isEqualTo(new CursorData(2L, null, START_AT));
    }

    @Test
    @DisplayName("마지막 페이지면 다음 커서가 없고, 카드에 게시 상태와 발표 완료 여부를 담는다")
    void getPosts_lastPage() {
        // given
        given(postRepository.findAdminPosts(eq(PostType.EVENT), isNull(), isNull(), any(LocalDateTime.class),
                isNull(), isNull(), eq(PageRequest.of(0, 11))))
                .willReturn(List.of(view(1L, START_AT)));

        // when
        AdminPostListResponse response = adminPostQueryService.getPosts(ADMIN_ID, PostType.EVENT, null, null, null, null);

        // then
        assertThat(response.hasNext()).isFalse();
        assertThat(response.nextCursor()).isNull();
        assertThat(response.posts()).singleElement()
                .satisfies(card -> {
                    assertThat(card.status()).isEqualTo(PostStatus.PUBLISHED);
                    assertThat(card.preview()).isEqualTo("미리보기");
                    assertThat(card.winnerAnnounced()).isTrue();
                });
    }

    @Test
    @DisplayName("상태, 검색어, 커서를 쿼리 조건으로 넘기고 검색어는 공백을 지우고 %와 _를 이스케이프한다")
    void getPosts_passesConditions() {
        // given
        String cursor = new CursorData(5L, null, START_AT).encode();
        given(postRepository.findAdminPosts(eq(PostType.NOTICE), eq("ENDED"), eq("50!%!_"), any(LocalDateTime.class),
                eq(START_AT), eq(5L), eq(PageRequest.of(0, 11))))
                .willReturn(List.of());

        // when
        AdminPostListResponse response = adminPostQueryService.getPosts(
                ADMIN_ID, PostType.NOTICE, PostStatus.ENDED, " 50%_ ", cursor, null);

        // then
        assertThat(response.posts()).isEmpty();
    }

    @Test
    @DisplayName("검색어가 공백뿐이면 검색 조건 없이 조회한다")
    void getPosts_blankKeyword() {
        // given
        given(postRepository.findAdminPosts(eq(PostType.NOTICE), isNull(), isNull(), any(LocalDateTime.class),
                isNull(), isNull(), eq(PageRequest.of(0, 11))))
                .willReturn(List.of());

        // when
        AdminPostListResponse response = adminPostQueryService.getPosts(ADMIN_ID, PostType.NOTICE, null, "  ", null, null);

        // then
        assertThat(response.posts()).isEmpty();
    }

    @Test
    @DisplayName("시작 일시가 없는 커서면 예외가 발생한다")
    void getPosts_invalidCursor() {
        // given
        String cursor = new CursorData(5L, 10L, null).encode();

        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPosts(ADMIN_ID, PostType.NOTICE, null, null, cursor, null))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", GlobalErrorCode.INVALID_CURSOR);
        verifyNoInteractions(postRepository);
    }

    @Test
    @DisplayName("당첨자 발표 목록을 요청하면 예외가 발생한다")
    void getPosts_winnerType() {
        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPosts(ADMIN_ID, PostType.WINNER, null, null, null, null))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", GlobalErrorCode.INVALID_REQUEST);
        verifyNoInteractions(postRepository);
    }

    @Test
    @DisplayName("관리자가 아니면 목록을 조회하지 않고 예외가 발생한다")
    void getPosts_forbidden() {
        // given
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN)).given(adminGuard).requireAdmin(ADMIN_ID);

        // when & then
        assertThatThrownBy(() -> adminPostQueryService.getPosts(ADMIN_ID, PostType.NOTICE, null, null, null, null))
                .isInstanceOf(CustomException.class)
                .hasFieldOrPropertyWithValue("errorCode", GlobalErrorCode.FORBIDDEN);
        verifyNoInteractions(postRepository);
    }

    private AdminPostView view(Long postId, LocalDateTime startAt) {
        return new TestAdminPostView(postId, PostType.NOTICE, "제목", "미리보기", null,
                startAt, END_AT, PostTarget.ALL, "환승이", true);
    }

    private record TestAdminPostView(Long postId, PostType type, String title, String preview, String imageUrl,
                                     LocalDateTime startAt, LocalDateTime endAt, PostTarget target,
                                     String authorNickname, Boolean winnerAnnounced) implements AdminPostView {
        public Long getPostId() { return postId; }
        public PostType getType() { return type; }
        public String getTitle() { return title; }
        public String getPreview() { return preview; }
        public String getImageUrl() { return imageUrl; }
        public LocalDateTime getStartAt() { return startAt; }
        public LocalDateTime getEndAt() { return endAt; }
        public PostTarget getTarget() { return target; }
        public String getAuthorNickname() { return authorNickname; }
        public Boolean getWinnerAnnounced() { return winnerAnnounced; }
    }

    // 이벤트와 당첨자 발표는 생성 메서드가 아직 없어 공지를 만든 뒤 종류만 바꾼다.
    private Post post(PostType type) {
        Post post = Post.notice(AUTHOR_ID, "제목", START_AT, END_AT, true, PostTarget.IOS);
        ReflectionTestUtils.setField(post, "id", POST_ID);
        ReflectionTestUtils.setField(post, "type", type);
        return post;
    }

    private PostSection section(Post post, String subtitle, String content, int displayOrder) {
        return PostSection.builder()
                .post(post).subtitle(subtitle).content(content).displayOrder(displayOrder)
                .build();
    }
}
