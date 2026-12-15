package com.cotato.nextstation.domain.post.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PostTarget {

    ALL("전체"),
    IOS("iOS"),
    ANDROID("Android"),
    WEB("Web");

    private final String description;
}
