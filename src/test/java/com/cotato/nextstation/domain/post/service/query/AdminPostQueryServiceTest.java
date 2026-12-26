package com.cotato.nextstation.domain.post.service.query;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.converter.AdminPostConverter;
import com.cotato.nextstation.domain.post.dto.response.AdminPostDetailResponse;
import com.cotato.nextstation.domain.post.dto.response.PostSectionResponse;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.entity.PostSection;
import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AdminPostQueryServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long AUTHOR_ID = 2L;
    private static final Long POST_ID = 10L;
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
                PostTarget.IOS, START_AT, END_AT, true, null, null, null, null, "환승이"));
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
