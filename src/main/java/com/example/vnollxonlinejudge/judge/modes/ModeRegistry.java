package com.example.vnollxonlinejudge.judge.modes;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 判题模式注册表，Spring 自动收集全部 JudgeMode Bean。 */
@Component
public class ModeRegistry {

    private final Map<String, JudgeMode> modes = new HashMap<>();

    public ModeRegistry(List<JudgeMode> modeList) {
        for (JudgeMode mode : modeList) {
            modes.put(mode.name().toLowerCase(Locale.ROOT), mode);
        }
    }

    public JudgeMode get(String name) {
        String key = name == null || name.isBlank() ? "standard" : name.toLowerCase(Locale.ROOT);
        JudgeMode mode = modes.get(key);
        if (mode == null) {
            throw new IllegalArgumentException("不支持的判题模式: " + name);
        }
        return mode;
    }
}
