package com.example.vnollxonlinejudge.judge;

import java.nio.file.Path;

/** 单个测试点：输入文件与期望输出文件（special judge 下输出文件可为空）。 */
public record TestCase(Path input, Path output) {
}
