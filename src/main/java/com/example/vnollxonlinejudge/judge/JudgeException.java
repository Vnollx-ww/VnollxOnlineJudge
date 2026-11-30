package com.example.vnollxonlinejudge.judge;

/** 评测流程内部异常，由 JudgeEngine 统一转换为“判题错误”。 */
public class JudgeException extends RuntimeException {
    public JudgeException(String message) {
        super(message);
    }

    public JudgeException(String message, Throwable cause) {
        super(message, cause);
    }
}
