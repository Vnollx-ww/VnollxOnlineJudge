package com.example.vnollxonlinejudge.judge.modes;

import com.example.vnollxonlinejudge.judge.OutputComparator;
import org.springframework.stereotype.Component;

@Component
public class FloatMode extends OutputCompareMode {

    @Override
    public String name() {
        return "float";
    }

    @Override
    protected boolean matches(String expected, String actual, double tolerance) {
        return OutputComparator.equalsWithFloatTolerance(expected, actual, tolerance);
    }
}
