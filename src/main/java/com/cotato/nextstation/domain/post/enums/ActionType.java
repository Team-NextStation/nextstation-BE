package com.cotato.nextstation.domain.post.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 이벤트 참여 버튼을 눌렀을 때 이동할 곳. 버튼이 없는 글은 null로 저장한다.
@Getter
@RequiredArgsConstructor
public enum ActionType {

    EXTERNAL_LINK("외부 링크"),
    COURSE_BROWSE("코스 둘러보기"),
    JOURNAL_WRITE("여행일지 작성");

    private final String description;
}
