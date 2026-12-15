package com.cotato.nextstation.domain.post.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostType {

    NOTICE("공지"),
    EVENT("이벤트"),
    WINNER("당첨자 발표");

    private final String description;
}
