package com.example.vnollxonlinejudge.judge;

/** 语言编译结果。脚本语言成功时 artifactId 为 null。 */
public record CompileResult(boolean ok, String artifactId, String status, String stderr) {

    public static CompileResult success(String artifactId) {
        return new CompileResult(true, artifactId, null, null);
    }

    public static CompileResult failure(String status, String stderr) {
        return new CompileResult(false, null, status, stderr);
    }
}
