package com.example.vnollxonlinejudge.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JudgeInfo {
    private String code;
    private String language;
    private Long time;
    private Long memory;
    private Long competitionId;
    private Long userId;
    private Long teamId;
    private Long problemId;
    private String createTime;
    private Long snowflakeId;
}
