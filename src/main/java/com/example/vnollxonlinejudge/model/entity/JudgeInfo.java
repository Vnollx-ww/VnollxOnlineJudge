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
    /** true 表示这是 OI 赛后结算消息，Consumer 不走 ACM 的实时统计逻辑。 */
    private Boolean oiSettlement;
}
