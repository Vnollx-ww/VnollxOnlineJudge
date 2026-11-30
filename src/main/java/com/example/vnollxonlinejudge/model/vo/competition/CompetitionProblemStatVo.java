package com.example.vnollxonlinejudge.model.vo.competition;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 比赛题目的通过数/提交数聚合结果（直接由 submission 表统计得出） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CompetitionProblemStatVo {
    private Long problemId;
    private Integer passCount;
    private Integer submitCount;
}
