package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.OutputComparator;
import org.springframework.stereotype.Component;

@Component
public class StandardMode extends OutputCompareMode {

    @Override
    public String name() {
        return "standard";
    }

    @Override
    protected boolean matches(String expected, String actual, double tolerance) {
        return OutputComparator.equalsIgnoringWhitespace(expected, actual);
    }
}
