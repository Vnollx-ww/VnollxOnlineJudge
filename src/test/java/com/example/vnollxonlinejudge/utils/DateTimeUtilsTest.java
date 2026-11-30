package com.example.vnollxonlinejudge.utils;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DateTimeUtilsTest {

    @Test
    void nowStringUsesBeijingFormat() {
        assertThat(DateTimeUtils.nowString()).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}");
    }

    @Test
    void formatHandlesNull() {
        assertThat(DateTimeUtils.format(null)).isNull();
        LocalDateTime time = LocalDateTime.of(2026, 1, 2, 3, 4, 5);
        assertThat(DateTimeUtils.format(time)).isEqualTo("2026-01-02 03:04:05");
    }

    @Test
    void parseOrNullReturnsNullForInvalidInput() {
        assertThat(DateTimeUtils.parseOrNull(null)).isNull();
        assertThat(DateTimeUtils.parseOrNull(" ")).isNull();
        assertThat(DateTimeUtils.parseOrNull("not-a-time")).isNull();
        assertThat(DateTimeUtils.parseOrNull("2026-01-02 03:04:05"))
                .isEqualTo(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
    }

    @Test
    void secondsUntilHandlesPastFutureAndInvalid() {
        String future = DateTimeUtils.format(
                LocalDateTime.now(DateTimeUtils.BEIJING_ZONE).plusSeconds(60));
        assertThat(DateTimeUtils.secondsUntil(future)).isBetween(50L, 70L);
        assertThat(DateTimeUtils.secondsUntil("2000-01-01 00:00:00")).isZero();
        assertThat(DateTimeUtils.secondsUntil(null)).isZero();
        assertThat(DateTimeUtils.secondsUntil("bad")).isZero();
    }
}
