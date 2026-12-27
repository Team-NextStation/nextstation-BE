package com.cotato.nextstation.domain.post.enums;

// 요청 플랫폼에는 ALL을 허용하지 않는다. ALL은 게시글의 노출 대상에만 사용한다.
public enum PostPlatform {
    IOS,
    ANDROID,
    WEB;

    public boolean matches(PostTarget target) {
        return target == PostTarget.ALL || name().equals(target.name());
    }
}
