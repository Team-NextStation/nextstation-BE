package com.cotato.nextstation.domain.post.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;

/**
 * 이벤트 팝업의 "오늘 하루 보지 않기"를 관리한다.
 * <p>
 * 클릭 시점부터 24시간 동안만 유효한 임시 상태라 RDB 테이블 대신 Redis 키 + TTL로 둔다.
 * 자정 기준으로 끊으면 늦은 시간에 누를수록 보장 시간이 짧아지는 문제가 있어(예: 23:59에 누르면 1분 뒤 재노출),
 * 클릭 시점부터 정확히 24시간을 보장하는 고정 TTL을 쓴다. 24시간이 지나면 키가 자동으로 사라지므로
 * 별도의 숨김 해제 로직이나 정리 배치가 필요 없다.
 */
@Repository
@RequiredArgsConstructor
public class EventHideRepository {

    private static final String KEY_FORMAT = "post:hide-today:%d:%d";
    private static final String HIDDEN_VALUE = "1";
    private static final Duration HIDE_DURATION = Duration.ofHours(24);

    private final RedisTemplate<String, String> redisTemplate;

    public boolean isHiddenToday(Long memberId, Long postId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key(memberId, postId)));
    }

    // 이미 숨겨둔 상태에서 다시 호출해도 그냥 덮어써서 TTL이 24시간으로 갱신된다.
    public void hideFor24Hours(Long memberId, Long postId) {
        redisTemplate.opsForValue().set(key(memberId, postId), HIDDEN_VALUE, HIDE_DURATION);
    }

    private String key(Long memberId, Long postId) {
        return KEY_FORMAT.formatted(memberId, postId);
    }
}
