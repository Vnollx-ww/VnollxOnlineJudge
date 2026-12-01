package com.example.vnollxonlinejudge.model.vo.competition;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class CompetitionRanklistVo {
    private List<ProblemRankVo> problems = new ArrayList<>();
    private List<UserRankVo> users = new ArrayList<>();
    /** 比赛是否已完成赛后结算（仅 OI 有意义；ACM 恒为 false）。 */
    private Boolean settled = false;
    /**
     * 该比赛仍在「等待评测 / 评测中」的提交数。
     * 前端据此判断比赛结束后是否还需要继续轮询榜单（尾单、OI 赛后结算）。
     */
    private Long pendingCount = 0L;

    @Data
    public static class ProblemRankVo {
        private Long id;
        private String title;
        private String label;
        private Integer passCount;
        private Integer submitCount;
    }

    @Data
    public static class UserRankVo {
        private Long id;
        private String name;
        private String type;
        private List<CompetitionTeamVo.MemberVo> members = new ArrayList<>();
        private Integer passCount;
        private Integer penaltyTime;
        private List<ProblemResultVo> problems = new ArrayList<>();
        private List<SubmissionRankVo> submissions = new ArrayList<>();
    }

    @Data
    public static class ProblemResultVo {
        private Long problemId;
        private Boolean solved = false;
        private Boolean firstSolve = false;
        private Integer wrongCount = 0;
        private Integer solveMinutes;
        private String solveTime;
        /** OI：本题得分；ACM 为 null。 */
        private Integer score;
        /** OI：本题满分（固定 100）；ACM 为 null。 */
        private Integer maxScore;
        /** OI：是否提交过本题。 */
        private Boolean submitted = false;
    }

    @Data
    public static class SubmissionRankVo {
        private Long id;
        private Long problemId;
        private String problemLabel;
        private String status;
        private String result;
        private String submitTime;
        private Integer submitMinutes;
        private String displayTime;
        /** OI/IOI：本次提交按通过测试点比例折算的得分（ACM 为 0，不展示）。 */
        private Integer score;
        /** OI/IOI：本次提交通过/总测试点。 */
        private Integer passCount;
        private Integer testCount;
    }
}
