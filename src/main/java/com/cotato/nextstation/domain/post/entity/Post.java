package com.cotato.nextstation.domain.post.entity;

import com.cotato.nextstation.domain.post.enums.ActionType;
import com.cotato.nextstation.domain.post.enums.PostStatus;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.enums.PostType;
import com.cotato.nextstation.domain.post.exception.PostErrorCode;
import com.cotato.nextstation.global.entity.BaseTimeEntity;
import com.cotato.nextstation.global.exception.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(
        name = "post",
        // 당첨자 발표는 이벤트당 1건만 등록 가능
        uniqueConstraints = @UniqueConstraint(name = "uk_post_event", columnNames = "event_id"),
        indexes = @Index(name = "idx_post_type_start", columnList = "type, start_at")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post extends BaseTimeEntity {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PostType type;

    // 작성한 관리자의 회원 ID (작성자가 탈퇴해도 글은 남도록 FK 걸지 않음)
    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(nullable = false, length = 100)
    private String title;

    // 당첨자 발표는 발표 일시 저장
    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    // null이면 종료 없이 계속 게시
    @Column(name = "end_at")
    private LocalDateTime endAt;

    @Column(name = "is_popup", nullable = false)
    private boolean isPopup;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostTarget target;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", length = 30)
    private ActionType actionType;

    @Column(name = "action_label", length = 50)
    private String actionLabel;

    // actionType이 EXTERNAL_LINK일 때만 값 있음
    @Column(name = "action_url", length = 500)
    private String actionUrl;

    // 당첨자 발표가 가리키는 원래 이벤트의 post ID
    @Column(name = "event_id")
    private Long eventId;

    @Builder(access = AccessLevel.PRIVATE)
    private Post(PostType type, Long authorId, String title, LocalDateTime startAt, LocalDateTime endAt,
                 boolean isPopup, PostTarget target, String imageUrl,
                 ActionType actionType, String actionLabel, String actionUrl, Long eventId) {
        this.type = type;
        this.authorId = authorId;
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.isPopup = isPopup;
        this.target = target;
        this.imageUrl = imageUrl;
        this.actionType = actionType;
        this.actionLabel = actionLabel;
        this.actionUrl = actionUrl;
        this.eventId = eventId;
    }

    public static Post notice(Long authorId, String title, LocalDateTime startAt, LocalDateTime endAt,
                              boolean isPopup, PostTarget target) {
        validatePeriod(startAt, endAt);
        return Post.builder()
                .type(PostType.NOTICE)
                .authorId(authorId)
                .title(title)
                .startAt(startAt)
                .endAt(endAt)
                .isPopup(isPopup)
                .target(target)
                .build();
    }

    // 작성자는 최초 등록한 관리자로 유지
    public void updateNotice(String title, LocalDateTime startAt, LocalDateTime endAt,
                             boolean isPopup, PostTarget target) {
        validatePeriod(startAt, endAt);
        this.title = title;
        this.startAt = startAt;
        this.endAt = endAt;
        this.isPopup = isPopup;
        this.target = target;
    }

    public static Post event(Long authorId, String title, String imageUrl, LocalDateTime startAt, LocalDateTime endAt,
                             boolean isPopup, PostTarget target,
                             ActionType actionType, String actionLabel, String actionUrl) {
        validatePeriod(startAt, endAt);
        validateAction(actionType, actionLabel, actionUrl);
        return Post.builder()
                .type(PostType.EVENT)
                .authorId(authorId)
                .title(title)
                .imageUrl(imageUrl)
                .startAt(startAt)
                .endAt(endAt)
                .isPopup(isPopup)
                .target(target)
                .actionType(actionType)
                .actionLabel(actionLabel)
                .actionUrl(actionUrl)
                .build();
    }

    // 작성자는 최초 등록한 관리자로 유지
    public void updateEvent(String title, String imageUrl, LocalDateTime startAt, LocalDateTime endAt,
                            boolean isPopup, PostTarget target,
                            ActionType actionType, String actionLabel, String actionUrl) {
        validatePeriod(startAt, endAt);
        validateAction(actionType, actionLabel, actionUrl);
        this.title = title;
        this.imageUrl = imageUrl;
        this.startAt = startAt;
        this.endAt = endAt;
        this.isPopup = isPopup;
        this.target = target;
        this.actionType = actionType;
        this.actionLabel = actionLabel;
        this.actionUrl = actionUrl;
    }

    // 노출 대상은 대상 이벤트의 노출 대상을 그대로 따른다. 이벤트는 발표가 등록되면 수정이 막히므로
    // (AdminEventCommandService) 생성 시점에만 받으면 되고, 이후 별도로 동기화할 필요가 없다.
    public static Post winner(Long authorId, Long eventId, String title, LocalDateTime startAt, LocalDateTime eventEndAt,
                              PostTarget target) {
        validateWinnerPeriod(startAt, eventEndAt);
        return Post.builder()
                .type(PostType.WINNER)
                .authorId(authorId)
                .eventId(eventId)
                .title(title)
                .startAt(startAt)
                .isPopup(false)
                .target(target)
                .build();
    }

    // 작성자는 최초 등록한 관리자로 유지. eventId·target은 글의 정체성이라 수정으로 바꿀 수 없다.
    public void updateWinner(String title, LocalDateTime startAt, LocalDateTime eventEndAt) {
        validateWinnerPeriod(startAt, eventEndAt);
        this.title = title;
        this.startAt = startAt;
    }

    // 시작 시각 정각부터 게시 중, 종료 시각 정각부터 종료로 간주
    public PostStatus getStatus(LocalDateTime now) {
        if (now.isBefore(startAt)) {
            return PostStatus.SCHEDULED;
        }
        if (endAt != null && !now.isBefore(endAt)) {
            return PostStatus.ENDED;
        }
        return PostStatus.PUBLISHED;
    }

    private static void validatePeriod(LocalDateTime startAt, LocalDateTime endAt) {
        if (endAt != null && !endAt.isAfter(startAt)) {
            throw new CustomException(PostErrorCode.INVALID_POST_PERIOD);
        }
    }

    // 발표 일시는 이벤트 종료 일시와 같거나 늦어야 한다 (이벤트 종료와 동시에 발표되는 것은 허용).
    // 종료 일시가 없는(상시) 이벤트는 비교 자체가 불가능하므로 기간 문제와는 다른 원인으로 별도 거부한다.
    private static void validateWinnerPeriod(LocalDateTime startAt, LocalDateTime eventEndAt) {
        if (eventEndAt == null) {
            throw new CustomException(PostErrorCode.EVENT_END_AT_REQUIRED_FOR_WINNER);
        }
        if (startAt.isBefore(eventEndAt)) {
            throw new CustomException(PostErrorCode.INVALID_WINNER_PERIOD);
        }
    }

    // actionType=null(참여 버튼 없음)이면 actionLabel·actionUrl도 비어 있어야 한다.
    // EXTERNAL_LINK는 actionLabel·actionUrl 모두 필요하고, 그 외(앱 화면 이동)는 actionLabel만 필요하다.
    private static void validateAction(ActionType actionType, String actionLabel, String actionUrl) {
        if (actionType == null) {
            if (StringUtils.hasText(actionLabel) || StringUtils.hasText(actionUrl)) {
                throw new CustomException(PostErrorCode.INVALID_ACTION_FIELDS);
            }
            return;
        }
        if (!StringUtils.hasText(actionLabel)) {
            throw new CustomException(PostErrorCode.ACTION_LABEL_REQUIRED);
        }
        if (actionType == ActionType.EXTERNAL_LINK) {
            if (!StringUtils.hasText(actionUrl)) {
                throw new CustomException(PostErrorCode.ACTION_URL_REQUIRED);
            }
        } else if (StringUtils.hasText(actionUrl)) {
            throw new CustomException(PostErrorCode.INVALID_ACTION_FIELDS);
        }
    }
}
