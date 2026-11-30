package com.example.vnollxonlinejudge.service;

import com.example.vnollxonlinejudge.service.serviceImpl.RedisServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RedisServiceImplTest {

    @Mock private StringRedisTemplate template;
    @Mock private ValueOperations<String, String> valueOperations;

    private RedisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RedisServiceImpl(template);
    }

    @Test
    void overwriteWritesEvenWhenKeyExists() {
        when(template.opsForValue()).thenReturn(valueOperations);

        assertThat(service.setKeyOverwrite("k", "v", 60)).isTrue();

        verify(valueOperations).set("k", "v", 60, TimeUnit.SECONDS);
    }

    @Test
    void overwriteRejectsNonPositiveTtl() {
        assertThat(service.setKeyOverwrite("k", "v", 0)).isFalse();
        verify(template, never()).opsForValue();
    }

    @Test
    void overwriteFailsClosedOnRedisException() {
        when(template.opsForValue()).thenReturn(valueOperations);
        org.mockito.Mockito.doThrow(new RuntimeException("down"))
                .when(valueOperations).set(anyString(), anyString(), anyLong(), eq(TimeUnit.SECONDS));

        assertThat(service.setKeyOverwrite("k", "v", 60)).isFalse();
    }

    @Test
    void getAndDeleteIsAtomicReadDelete() {
        when(template.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete("k")).thenReturn("v");

        assertThat(service.getAndDelete("k")).isEqualTo("v");
        verify(valueOperations).getAndDelete("k");
    }

    @Test
    void getAndDeleteHandlesBlankAndFailure() {
        assertThat(service.getAndDelete(null)).isNull();
        assertThat(service.getAndDelete("")).isNull();
        verify(template, never()).opsForValue();

        when(template.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.getAndDelete("k")).thenThrow(new RuntimeException("down"));
        assertThat(service.getAndDelete("k")).isNull();
    }
}
