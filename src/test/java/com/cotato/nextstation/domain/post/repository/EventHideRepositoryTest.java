package com.cotato.nextstation.domain.post.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EventHideRepositoryTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;
    @InjectMocks private EventHideRepository eventHideRepository;

    @Test
    void hideFor24Hours_setsKeyWithTtl() {
        given(redisTemplate.opsForValue()).willReturn(valueOperations);

        eventHideRepository.hideFor24Hours(1L, 10L);

        verify(valueOperations).set("post:hide-today:1:10", "1", Duration.ofHours(24));
    }

    @Test
    void isHiddenToday_true() {
        given(redisTemplate.hasKey("post:hide-today:1:10")).willReturn(true);

        assertThat(eventHideRepository.isHiddenToday(1L, 10L)).isTrue();
    }

    @Test
    void isHiddenToday_false() {
        given(redisTemplate.hasKey(anyString())).willReturn(false);

        assertThat(eventHideRepository.isHiddenToday(1L, 10L)).isFalse();
    }
}
