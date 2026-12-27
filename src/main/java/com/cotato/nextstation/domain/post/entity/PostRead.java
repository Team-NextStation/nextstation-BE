package com.cotato.nextstation.domain.post.entity;

import com.cotato.nextstation.domain.member.entity.Member;
import com.cotato.nextstation.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "post_read",
        uniqueConstraints = @UniqueConstraint(name = "uk_post_read_member_post", columnNames = {"member_id", "post_id"}),
        indexes = @Index(name = "idx_post_read_post", columnList = "post_id"))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PostRead extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, foreignKey = @ForeignKey(name = "fk_post_read_member"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false, foreignKey = @ForeignKey(name = "fk_post_read_post"))
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Post post;

    @Column(name = "read_at", nullable = false, updatable = false)
    private LocalDateTime readAt;

    public static PostRead of(Member member, Post post, LocalDateTime readAt) {
        PostRead postRead = new PostRead();
        postRead.member = member;
        postRead.post = post;
        postRead.readAt = readAt;
        return postRead;
    }
}
