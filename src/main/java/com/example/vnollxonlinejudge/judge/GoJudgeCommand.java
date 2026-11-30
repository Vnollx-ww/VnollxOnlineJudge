package com.example.vnollxonlinejudge.judge;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * go-judge /run 的单个 cmd 载荷构造器。
 *
 * <p>与 Python 版 language/mode 策略保持同一份字段语义：
 * files[0] 是 stdin，copyIn 传源码内容或编译产物 fileId。</p>
 */
public final class GoJudgeCommand {
    private static final long DEFAULT_FILE_MAX = 10L * 1024 * 1024;

    private final List<String> args;
    private final List<String> env;
    private final String stdin;
    private final long cpuLimitNs;
    private final long memoryLimitBytes;
    private final Long stackLimitBytes;
    private final int procLimit;
    private final Map<String, Map<String, Object>> copyIn;
    private final List<String> copyOut;
    private final List<String> copyOutCached;
    private final long stdoutMax;
    private final long stderrMax;

    private GoJudgeCommand(Builder b) {
        this.args = b.args;
        this.env = b.env;
        this.stdin = b.stdin;
        this.cpuLimitNs = b.cpuLimitNs;
        this.memoryLimitBytes = b.memoryLimitBytes;
        this.stackLimitBytes = b.stackLimitBytes;
        this.procLimit = b.procLimit;
        this.copyIn = b.copyIn;
        this.copyOut = b.copyOut;
        this.copyOutCached = b.copyOutCached;
        this.stdoutMax = b.stdoutMax;
        this.stderrMax = b.stderrMax;
    }

    public static Builder builder() {
        return new Builder();
    }

    public Map<String, Object> toMap() {
        Map<String, Object> cmd = new LinkedHashMap<>();
        cmd.put("args", args);
        cmd.put("env", env);

        List<Map<String, Object>> files = new ArrayList<>();
        files.add(Map.of("content", stdin == null ? "" : stdin));
        files.add(Map.of("name", "stdout", "max", stdoutMax));
        files.add(Map.of("name", "stderr", "max", stderrMax));
        cmd.put("files", files);

        cmd.put("cpuLimit", cpuLimitNs);
        cmd.put("memoryLimit", memoryLimitBytes);
        if (stackLimitBytes != null) {
            cmd.put("stackLimit", stackLimitBytes);
        }
        cmd.put("procLimit", procLimit);
        cmd.put("copyIn", copyIn);
        cmd.put("copyOut", copyOut);
        if (!copyOutCached.isEmpty()) {
            cmd.put("copyOutCached", copyOutCached);
        }
        return cmd;
    }

    public static final class Builder {
        private List<String> args = List.of();
        private List<String> env = List.of("PATH=/usr/bin:/bin");
        private String stdin = "";
        private long cpuLimitNs;
        private long memoryLimitBytes;
        private Long stackLimitBytes;
        private int procLimit = 50;
        private final Map<String, Map<String, Object>> copyIn = new LinkedHashMap<>();
        private List<String> copyOut = List.of("stdout", "stderr");
        private List<String> copyOutCached = List.of();
        private long stdoutMax = DEFAULT_FILE_MAX;
        private long stderrMax = DEFAULT_FILE_MAX;

        private Builder() {}

        public Builder args(String... values) { this.args = List.of(values); return this; }
        public Builder env(String... values) { this.env = List.of(values); return this; }
        public Builder stdin(String value) { this.stdin = value; return this; }
        public Builder cpuLimitNs(long value) { this.cpuLimitNs = value; return this; }
        public Builder memoryLimitBytes(long value) { this.memoryLimitBytes = value; return this; }
        public Builder stackLimitBytes(Long value) { this.stackLimitBytes = value; return this; }
        public Builder procLimit(int value) { this.procLimit = value; return this; }

        public Builder copyInContent(String name, String content) {
            this.copyIn.put(name, Map.of("content", content == null ? "" : content));
            return this;
        }

        public Builder copyInFileId(String name, String fileId) {
            this.copyIn.put(name, Map.of("fileId", fileId));
            return this;
        }

        public Builder copyOut(String... names) { this.copyOut = List.of(names); return this; }
        public Builder copyOutCached(String... names) { this.copyOutCached = List.of(names); return this; }
        public Builder stdoutMax(long value) { this.stdoutMax = value; return this; }
        public Builder stderrMax(long value) { this.stderrMax = value; return this; }

        public GoJudgeCommand build() {
            return new GoJudgeCommand(this);
        }
    }
}
