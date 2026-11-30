package com.example.vnollxonlinejudge.judge;

import java.util.ArrayList;
import java.util.List;

/**
 * 输出比较：标准 / 浮点容差 / 换行符归一。
 * 与 judge-agent/judge/compare.py 保持一致。
 */
public final class OutputComparator {

    private OutputComparator() {}

    public static String normalizeLineEndings(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\r\n", "\n").replace("\r", "\n");
    }

    public static boolean equalsIgnoringWhitespace(String expected, String actual) {
        return tokenize(expected).equals(tokenize(actual));
    }

    public static boolean equalsWithFloatTolerance(String expected, String actual, double tolerance) {
        List<String> expectedTokens = tokenize(expected);
        List<String> actualTokens = tokenize(actual);
        if (expectedTokens.size() != actualTokens.size()) {
            return false;
        }
        for (int i = 0; i < expectedTokens.size(); i++) {
            String expectedToken = expectedTokens.get(i);
            String actualToken = actualTokens.get(i);
            Double expectedNumber = parseFiniteDouble(expectedToken);
            if (expectedNumber == null) {
                if (!expectedToken.equals(actualToken)) {
                    return false;
                }
                continue;
            }
            Double actualNumber = parseFiniteDouble(actualToken);
            if (actualNumber == null) {
                return false;
            }
            double diff = Math.abs(actualNumber - expectedNumber);
            if (diff > tolerance && diff > tolerance * Math.abs(expectedNumber)) {
                return false;
            }
        }
        return true;
    }

    private static List<String> tokenize(String value) {
        String normalized = normalizeLineEndings(value);
        if (normalized.isBlank()) {
            return List.of();
        }
        String[] parts = normalized.strip().split("\\s+");
        List<String> tokens = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (!part.isEmpty()) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static Double parseFiniteDouble(String token) {
        if (token.startsWith("0x") || token.startsWith("0X")) {
            return null;
        }
        try {
            double value = Double.parseDouble(token);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
