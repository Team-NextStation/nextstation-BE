package com.cotato.nextstation.domain.post.service.command;

import com.cotato.nextstation.domain.image.service.command.ImageCommandService;
import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.domain.member.entity.MemberRole;
import com.cotato.nextstation.domain.member.entity.MemberStatus;
import com.cotato.nextstation.domain.member.repository.MemberRepository;
import com.cotato.nextstation.domain.member.service.query.AdminGuard;
import com.cotato.nextstation.domain.post.dto.request.AdminEventRequest;
import com.cotato.nextstation.domain.post.dto.request.PostSectionRequest;
import com.cotato.nextstation.domain.post.enums.PostTarget;
import com.cotato.nextstation.domain.post.repository.PostRepository;
import com.cotato.nextstation.domain.post.repository.PostSectionRepository;
import com.cotato.nextstation.global.config.JpaAuditingConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * 이전 이미지 삭제가 "트랜잭션 커밋 이후에만, 그리고 커밋됐을 때만" 실행되는지를 실제 트랜잭션으로 검증한다.
 * Mockito 단위 테스트는 트랜잭션이 비활성 상태인 폴백 분기만 타므로, 이 경로는 단위 테스트로 증명할 수 없다.
 * <p>
 * {@code @DataJpaTest}가 기본으로 테스트마다 거는 롤백 트랜잭션 안에서는 서비스의 {@code @Transactional}이
 * 그 트랜잭션에 합류할 뿐 실제로 커밋되지 않아 afterCommit 콜백이 평생 실행되지 않는다.
 * 그래서 클래스 레벨에서 {@code Propagation.NOT_SUPPORTED}로 테스트 트랜잭션 자체를 꺼서,
 * 서비스 메서드 호출 하나하나가 진짜 최상위 트랜잭션으로 커밋되게 만든다. 그 대신 각 테스트 뒤에 직접 데이터를 정리한다.
 */
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.sql.init.mode=never"
})
@AutoConfigureTestDatabase
@Import({AdminEventCommandService.class, PostSectionCommandService.class, AdminGuard.class, JpaAuditingConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AdminEventCommandServiceIntegrationTest {

    private static final LocalDateTime START_AT = LocalDateTime.of(2027, 1, 5, 10, 0);
    private static final LocalDateTime END_AT = LocalDateTime.of(2027, 1, 14, 23, 59);
    private static final String OLD_IMAGE_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/old.jpg";
    private static final String NEW_IMAGE_URL =
            "https://test-bucket.s3.ap-northeast-2.amazonaws.com/images/static/events/new.jpg";

    @Autowired
    private AdminEventCommandService adminEventCommandService;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private PostSectionRepository postSectionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private ImageCommandService imageCommandService;

    private Long adminId;

    @BeforeEach
    void setUp() {
        Member admin = Member.builder().email("admin@nextstation.com").password("encoded").build();
        ReflectionTestUtils.setField(admin, "role", MemberRole.ADMIN);
        ReflectionTestUtils.setField(admin, "status", MemberStatus.ACTIVE);
        memberRepository.saveAndFlush(admin);
        adminId = admin.getId();
    }

    // 테스트 트랜잭션을 꺼뒀기 때문에(NOT_SUPPORTED) 각 테스트의 변경이 실제로 커밋되어 다음 테스트로 새어나간다.
    @AfterEach
    void cleanUp() {
        postSectionRepository.deleteAll();
        postRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    @DisplayName("이벤트 이미지를 교체하는 수정이 커밋되면 이전 이미지가 실제로 삭제 호출된다")
    void updateEvent_realCommit_deletesOldImageAfterCommit() {
        Long postId = createEvent(OLD_IMAGE_URL);

        adminEventCommandService.updateEvent(adminId, postId, requestWithImage(NEW_IMAGE_URL));

        // 트랜잭션 프록시가 메서드를 리턴하기 전에 커밋까지 끝내므로, 여기선 이미 afterCommit 콜백이 실행된 뒤다.
        then(imageCommandService).should().deleteImage(OLD_IMAGE_URL, adminId);
    }

    @Test
    @DisplayName("이벤트 삭제가 커밋되면 이미지가 실제로 삭제 호출된다")
    void deleteEvent_realCommit_deletesImageAfterCommit() {
        Long postId = createEvent(OLD_IMAGE_URL);

        adminEventCommandService.deleteEvent(adminId, postId);

        then(imageCommandService).should().deleteImage(OLD_IMAGE_URL, adminId);
    }

    @Test
    @DisplayName("이미지를 교체하는 수정을 포함한 바깥 트랜잭션이 롤백되면 이미지는 삭제되지 않는다")
    void updateEvent_outerTransactionRolledBack_doesNotDeleteImage() {
        Long postId = createEvent(OLD_IMAGE_URL);
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);

        // updateEvent의 @Transactional(REQUIRED)은 이 바깥 트랜잭션에 합류하므로,
        // 바깥 트랜잭션이 롤백되면 updateEvent 안에서 등록한 afterCommit 동기화도 결코 실행되지 않는다.
        assertThatThrownBy(() -> transactionTemplate.execute(status -> {
            adminEventCommandService.updateEvent(adminId, postId, requestWithImage(NEW_IMAGE_URL));
            throw new IllegalStateException("강제 롤백");
        })).isInstanceOf(IllegalStateException.class);

        then(imageCommandService).should(never()).deleteImage(anyString(), anyLong());
    }

    private Long createEvent(String imageUrl) {
        return adminEventCommandService.createEvent(adminId, requestWithImage(imageUrl)).postId();
    }

    private AdminEventRequest requestWithImage(String imageUrl) {
        return new AdminEventRequest("제목", imageUrl, List.of(new PostSectionRequest("소제목", "본문")),
                null, null, null, PostTarget.ALL, START_AT, END_AT, false);
    }
}
