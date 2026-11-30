package com.example.vnollxonlinejudge.judge.languages;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 语言运行器注册表，Spring 自动收集全部 LanguageRunner Bean。 */
@Component
public class LanguageRegistry {

    private final Map<String, LanguageRunner> runners = new HashMap<>();

    public LanguageRegistry(List<LanguageRunner> runnerList) {
        for (LanguageRunner runner : runnerList) {
            runners.put(runner.name().toLowerCase(Locale.ROOT), runner);
            for (String alias : runner.aliases()) {
                runners.put(alias.toLowerCase(Locale.ROOT), runner);
            }
        }
    }

    public LanguageRunner get(String language) {
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("不支持的语言: ");
        }
        LanguageRunner runner = runners.get(language.toLowerCase(Locale.ROOT));
        if (runner == null) {
            throw new IllegalArgumentException("不支持的语言: " + language);
        }
        return runner;
    }
}
