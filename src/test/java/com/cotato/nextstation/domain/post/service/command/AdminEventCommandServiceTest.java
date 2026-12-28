package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.image.exception.ImageErrorCode;
import com.cotato.nextstation.domain.image.service.command.ImageCommandService;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminEventRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.entity.Post;
import com.cotato.nextstation.domain.post.enums.ActionType;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;

@ExtendWith(MockitoExtension.class)
class AdminEventCommandServiceTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long OTHER_ADMIN_ID = 2L;
    private static final Long POST_ID = 10L;
    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);
    private static final String IMAGE_URL = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/uuid.jpg";
    private static final String NEW_IMAGE_URL = "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/new-uuid.jpg";

    @InjectMocks
    private AdminEventCommandService adminEventCommandService;

    @Mock
    private AdminGuard adminGuard;

    @Mock
    private PostRepository postRepository;

    @Mock
    private PostSectionCommandService postSectionCommandService;

    @Mock
    private ImageCommandService imageCommandService;

    @Test
    @DisplayName("이벤트를 등록하면 글과 항목을 저장하고 글 ID를 반환한다")
    void createEvent_success() {
        // given
        Post saved = event();
        AdminEventRequest request = request("새 이벤트");
        given(postRepository.save(any(Post.class))).willReturn(saved);

        // when
        Long postId = adminEventCommandService.createEvent(ADMIN_ID, request).postId();

        // then
        assertThat(postId).isEqualTo(POST_ID);
        then(imageCommandService).should().validateEventImageUrl(IMAGE_URL);
        then(postSectionCommandService).should().createSections(saved, request.sections());
    }

    @Test
    @DisplayName("관리자가 아니면 등록, 수정, 삭제 모두 글에 접근하지 않고 거부된다")
    void notAdmin_forbidden() {
        // given
        willThrow(new CustomException(GlobalErrorCode.FORBIDDEN)).given(adminGuard).requireAdmin(ADMIN_ID);

        // when & then
        assertThatThrownBy(() -> adminEventCommandService.createEvent(ADMIN_ID, request("제목")))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request("제목")))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> adminEventCommandService.deleteEvent(ADMIN_ID, POST_ID))
                .extracting("errorCode").isEqualTo(GlobalErrorCode.FORBIDDEN);
        then(postRepository).shouldHaveNoInteractions();
        then(imageCommandService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("이벤트를 수정하면 값과 항목이 교체되고 작성자는 유지된다")
    void updateEvent_success() {
        // given
        Post event = event();
        AdminEventRequest request = request("수정한 제목");
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));

        // when
        adminEventCommandService.updateEvent(OTHER_ADMIN_ID, POST_ID, request);

        // then
        assertThat(event.getTitle()).isEqualTo("수정한 제목");
        assertThat(event.getTarget()).isEqualTo(PostTarget.IOS);
        assertThat(event.getEndAt()).isEqualTo(END_AT);
        assertThat(event.isPopup()).isFalse();
        assertThat(event.getAuthorId()).isEqualTo(ADMIN_ID);
        then(postSectionCommandService).should().replaceSections(event, request.sections());
        then(imageCommandService).should(never()).deleteImage(anyString(), anyLong());
    }

    @Test
    @DisplayName("이벤트 이미지를 교체하면 이전 이미지를 S3에서 삭제한다")
    void updateEvent_imageChanged_deletesOldImage() {
        // given
        Post event = event();
        AdminEventRequest request = new AdminEventRequest("수정한 제목", NEW_IMAGE_URL,
                List.of(new PostSectionRequest("소제목", "본문")), null, null, null, PostTarget.IOS, START_AT, END_AT, false);
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));

        // when
        adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request);

        // then
        then(imageCommandService).should().deleteImage(IMAGE_URL, ADMIN_ID);
    }

    @Test
    @DisplayName("같은 이미지에 쿼리·프래그먼트만 붙여 보내면 400이고, 항목 교체나 이미지 삭제가 일어나지 않는다")
    void updateEvent_imageUrlWithFragment_rejectedBeforeAnyChange() {
        // given: 이미지 자체는 바뀌지 않았지만 프래그먼트가 붙은 요청 — ImageCommandService가 이를 거부한다고 가정
        Post event = event();
        String decoratedImageUrl = IMAGE_URL + "#preview";
        AdminEventRequest request = new AdminEventRequest("수정한 제목", decoratedImageUrl,
                List.of(new PostSectionRequest("소제목", "본문")), null, null, null, PostTarget.IOS, START_AT, END_AT, false);
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));
        willThrow(new CustomException(ImageErrorCode.INVALID_IMAGE_URL_FORMAT))
                .given(imageCommandService).validateEventImageUrl(decoratedImageUrl);

        // when & then
        assertThatThrownBy(() -> adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request))
                .extracting("errorCode")
                .isEqualTo(ImageErrorCode.INVALID_IMAGE_URL_FORMAT);
        assertThat(event.getTitle()).isEqualTo("기존 제목");
        then(postSectionCommandService).shouldHaveNoInteractions();
        then(imageCommandService).should(never()).deleteImage(anyString(), anyLong());
    }

    @Test
    @DisplayName("당첨자 발표가 등록된 이벤트는 수정할 수 없다")
    void updateEvent_lockedByWinner_throws() {
        // given
        Post event = event();
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(POST_ID)).willReturn(Optional.of(winner()));

        // when & then
        assertThatThrownBy(() -> adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request("수정한 제목")))
                .extracting("errorCode").isEqualTo(PostErrorCode.EVENT_LOCKED_BY_WINNER);
        assertThat(event.getTitle()).isEqualTo("기존 제목");
        then(postSectionCommandService).shouldHaveNoInteractions();
        then(imageCommandService).shouldHaveNoInteractions();
    }

    @Test
    @DisplayName("당첨자 발표가 등록된 이벤트는 삭제할 수 없다")
    void deleteEvent_lockedByWinner_throws() {
        // given
        Post event = event();
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));
        given(postRepository.findByEventIdForUpdate(POST_ID)).willReturn(Optional.of(winner()));

        // when & then
        assertThatThrownBy(() -> adminEventCommandService.deleteEvent(ADMIN_ID, POST_ID))
                .extracting("errorCode").isEqualTo(PostErrorCode.EVENT_LOCKED_BY_WINNER);
        then(postSectionCommandService).shouldHaveNoInteractions();
        then(postRepository).should(never()).delete(any(Post.class));
    }

    @Test
    @DisplayName("이벤트를 삭제하면 항목을 먼저 지우고 글을 지운 뒤 이미지도 삭제한다")
    void deleteEvent_success() {
        // given
        Post event = event();
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(event));

        // when
        adminEventCommandService.deleteEvent(ADMIN_ID, POST_ID);

        // then
        InOrder order = inOrder(postSectionCommandService, postRepository);
        order.verify(postSectionCommandService).deleteSections(event);
        order.verify(postRepository).delete(event);
        then(imageCommandService).should().deleteImage(IMAGE_URL, ADMIN_ID);
    }

    @Test
    @DisplayName("존재하지 않는 글은 수정, 삭제할 수 없다")
    void notFound_throws() {
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.empty());

        assertPostNotFound();
    }

    @Test
    @DisplayName("존재하지 않는 글은 이미지 URL 형식이 잘못됐어도 404가 우선이고 이미지는 검증하지 않는다")
    void updateEvent_notFound_takesPriorityOverInvalidImageUrl() {
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.empty());
        AdminEventRequest request = new AdminEventRequest("제목", "https://evil.example.org/a.jpg",
                List.of(new PostSectionRequest("소제목", "본문")), null, null, null, PostTarget.IOS, START_AT, END_AT, false);

        assertThatThrownBy(() -> adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        then(imageCommandService).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @EnumSource(value = PostType.class, names = "EVENT", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("이벤트가 아닌 글은 이벤트 API로 수정, 삭제할 수 없다")
    void notEvent_throws(PostType type) {
        Post post = event();
        ReflectionTestUtils.setField(post, "type", type);
        given(postRepository.findByIdForUpdate(POST_ID)).willReturn(Optional.of(post));

        assertPostNotFound();
    }

    private void assertPostNotFound() {
        assertThatThrownBy(() -> adminEventCommandService.updateEvent(ADMIN_ID, POST_ID, request("제목")))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        assertThatThrownBy(() -> adminEventCommandService.deleteEvent(ADMIN_ID, POST_ID))
                .extracting("errorCode").isEqualTo(PostErrorCode.POST_NOT_FOUND);
        then(postSectionCommandService).shouldHaveNoInteractions();
    }

    private Post event() {
        Post event = Post.event(ADMIN_ID, "기존 제목", IMAGE_URL, START_AT, START_AT.plusDays(1), true, PostTarget.ALL,
                ActionType.EXTERNAL_LINK, "문구", "https://example.com");
        ReflectionTestUtils.setField(event, "id", POST_ID);
        return event;
    }

    private Post winner() {
        return Post.winner(ADMIN_ID, POST_ID, "당첨자 발표", END_AT, END_AT, PostTarget.ALL);
    }

    private AdminEventRequest request(String title) {
        return new AdminEventRequest(title, IMAGE_URL, List.of(new PostSectionRequest("소제목", "본문")),
                null, null, null, PostTarget.IOS, START_AT, END_AT, false);
    }
}
