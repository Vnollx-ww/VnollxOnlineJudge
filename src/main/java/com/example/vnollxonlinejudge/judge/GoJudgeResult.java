package com.example.vnollxonlinejudge.judge;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

/**
 * go-judge /run 单条 cmd 的返回结果。
 * 只映射评测需要的字段，其余字段由 Jackson 忽略。
 */
@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class GoJudgeResult {
    private String status;
    private Integer exitStatus;
    private Long time;
    private Long memory;
    private Map<String, String> files;
    private Map<String, String> fileIds;

    public String stdout() {
        return files == null || files.get("stdout") == null ? "" : files.get("stdout");
    }

    public String stderr() {
        return files == null ? null : files.get("stderr");
    }

    public String fileId(String name) {
        return fileIds == null ? null : fileIds.get(name);
    }
}
