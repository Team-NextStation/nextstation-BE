package com.cotato.nextstation.domain.post.repository;

import com.cotato.nextstation.domain.post.enums.PostType;

import java.time.LocalDateTime;

public interface UserPostListView {
    Long getPostId();
    PostType getType();
    String getTitle();
    LocalDateTime getStartAt();
    LocalDateTime getEndAt();
    Long getEventId();
    String getEventTitle();
}
