package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminNoticeRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.global.exception.CustomException;
import com.cotato.nextstation.global.exception.error.GlobalErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;

@ExtendWith(MockitoExtension.class)
class AdminNoticeCommandServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long OTHER_ADMIN_ID = 2L;
    private static final Long POST_ID = 10L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);

    @InjectMocks
    private AdminNoticeCommandService adminNoticeCommandService;

    @Mock
    private AdminGuard adminGuard;

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostSectionCommandService postSectionCommandService;

    @Test
    @DisplayName("공지를 등록하면 글과 항목을 저장하고 글 ID를 반환한다")
    void createNotice_success() {
        // given
        Post saved = notice();
        AdminNoticeRequest request = request("새 공지");
        given(postRepository.save(any(Post.class))).willReturn(saved);

        // when
        Long postId = adminNoticeCommandService.createNotice(ADMIN_ID, request).postId();

        // then
        assertThat(postId).isEqualTo(POST_ID);
        then(postSectionCommandService).should().createSections(saved, request.sections());
    }

    @Test
    @DisplayName("관리자가 아니면 등록, 수정, 삭제 모두 글에 접근하지 않고 거부된다")
    void notAdmin_forbidden() {
        // given
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN)).given(adminGuard).requireAdmin(ADMIN_ID);

        // when & then
        assertThatThrownBy(() -> adminNoticeCommandService.createNotice(ADMIN_ID, request("제목")))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminNoticeCommandService.updateNotice(ADMIN_ID, POST_ID, request("제목")))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminNoticeCommandService.deleteNotice(ADMIN_ID, POST_ID))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        then(postRepository).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("공지를 수정하면 값과 항목이 교체되고 작성자는 유지된다")
    void updateNotice_success() {
        // given
        Post notice = notice();
        AdminNoticeRequest request = request("수정한 제목");
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(notice));

        // when
        adminNoticeCommandService.updateNotice(OTHER_ADMIN_ID, POST_ID, request);

        // then
        assertThat(notice.getTitle()).isEqualTo("수정한 제목");
        assertThat(notice.getTarget()).isEqualTo(PostTarget.IOS);
        assertThat(notice.getEndAt()).isNull();
        assertThat(notice.isPopup()).isFalse();
        assertThat(notice.getAuthorId()).isEqualTo(ADMIN_ID);
        then(postSectionCommandService).should().replaceSections(notice, request.sections());
    }

    @Test
    @DisplayName("공지를 삭제하면 항목을 먼저 지우고 글을 지운다")
    void deleteNotice_success() {
        // given
        Post notice = notice();
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(notice));

        // when
        adminNoticeCommandService.deleteNotice(ADMIN_ID, POST_ID);

        // then
        InOrder order = inOrder(postSectionCommandService, postRepository);
        order.verify(postSectionCommandService).deleteSections(notice);
        order.verify(postRepository).delete(notice);
    }

    @Test
    @DisplayName("존재하지 않는 글은 수정, 삭제할 수 없다")
    void notFound_throws() {
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.empty());

        assertPostNotFound();
    }

    @ParameterizedTest
    @EnumSource(value = PostType.class, names = "NOTICE", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("공지가 아닌 글은 공지 API로 수정, 삭제할 수 없다")
    void notNotice_throws(PostType type) {
        Post post = notice();
        ReflectionTestUtils.setField(post, "type", type);
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(post));

        assertPostNotFound();
    }

    private void assertPostNotFound() {
        assertThatThrownBy(() -> adminNoticeCommandService.updateNotice(ADMIN_ID, POST_ID, request("제목")))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        assertThatThrownBy(() -> adminNoticeCommandService.deleteNotice(ADMIN_ID, POST_ID))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        then(postSectionCommandService).shouldHaveNoInteractions();
    }

    private Post notice() {
        Post notice = Post.notice(ADMIN_ID, "기존 제목", START_AT, START_AT.plusDays(1), true, PostTarget.ALL);
        ReflectionTestUtils.setField(notice, "id", POST_ID);
        return notice;
    }

    private AdminNoticeRequest request(String title) {
        return new AdminNoticeRequest(title, List.of(new PostSectionRequest("소제목", "본문")),
                PostTarget.IOS, START_AT, null, false);
    }
}
