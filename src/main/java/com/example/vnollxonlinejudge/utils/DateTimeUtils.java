package com.example.vnollxonlinejudge.utils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 全站统一时间格式：东八区、yyyy-MM-dd HH:mm:ss。
 */
public final class DateTimeUtils {

    public static final ZoneId BEIJING_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private DateTimeUtils() {
    }

    public static String nowString() {
        return LocalDateTime.now(BEIJING_ZONE).format(DATE_TIME_FORMATTER);
    }

    public static String format(LocalDateTime time) {
        return time == null ? null : time.format(DATE_TIME_FORMATTER);
    }

    public static LocalDateTime parseOrNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            return null;
        }
    }

    /** 距离指定时间还有多少秒；解析失败返回 0。 */
    public static long secondsUntil(String endTime) {
        LocalDateTime end = parseOrNull(endTime);
        if (end == null) {
            return 0;
        }
        long seconds = Duration.between(LocalDateTime.now(BEIJING_ZONE), end).getSeconds();
        return Math.max(seconds, 0);
    }
}
