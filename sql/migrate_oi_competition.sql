-- OI 赛制存量库迁移（一次性执行）。
-- 新建库直接使用 create_tables.sql，无需执行本文件。

ALTER TABLE competition
    ADD COLUMN rule varchar(8) DEFAULT 'ACM' NOT NULL,
    ADD COLUMN is_settled tinyint(1) DEFAULT 0 NOT NULL;

-- OI：同一用户/队伍同一题只保留一条最终代码
CREATE INDEX submission_competition_id_problem_id_user_id_index
    ON submission (competition_id, problem_id, user_id);

CREATE INDEX submission_competition_id_problem_id_team_id_index
    ON submission (competition_id, problem_id, team_id);

INSERT IGNORE INTO dict_data (dict_type, dict_label, dict_value, sort, css_class, list_class, is_default, status, remark)
VALUES ('JUDGE_RESULT_STATUS', '已保存', '已保存', 0, 'default', 'default', 0, 1, 'OI 赛制已保存，赛后统一评测');
