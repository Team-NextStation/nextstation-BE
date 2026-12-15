package com.cotato.nextstation.domain.post.entity;

import com.cotato.nextstation.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 글 본문을 이루는 항목(소제목 + 본문)
@Entity
@Getter
@Table(
        name = "post_section",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_post_section_order",
                columnNames = {"post_id", "display_order"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostSection extends BaseTimeEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @Column(length = 100)
    private String subtitle;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    // 0부터 시작
    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Builder
    private PostSection(Post post, String subtitle, String content, int displayOrder) {
        this.post = post;
        this.subtitle = subtitle;
        this.content = content;
        this.displayOrder = displayOrder;
    }
}
