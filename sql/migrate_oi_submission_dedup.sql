-- OI 保存去重（存量库一次性执行；新库直接使用 create_tables.sql）。
-- 目的：同一用户/队伍并发保存同一题时，服务层“先查后插”可能生成两条“已保存”记录；
-- 用可空列 + 唯一索引在数据库层兜底。ACM 提交该列始终为 NULL，不受影响（唯一索引允许多个 NULL）。

ALTER TABLE submission
    ADD COLUMN oi_dedup_key VARCHAR(80) NULL COMMENT 'OI 保存去重键：竞赛:题目:用户/队伍；ACM 为 NULL',
    ADD UNIQUE KEY uk_submission_oi_dedup (oi_dedup_key);

-- 回填历史 OI 记录：每组（比赛+题目+参赛者）只回填最新一条，
-- 历史遗留的重复行保持 NULL，不删除任何数据；之后的保存会走新的原子 upsert。
UPDATE submission s
JOIN (
    SELECT id,
           CONCAT(competition_id, ':', problem_id, ':',
                  IF(team_id IS NOT NULL, CONCAT('T', team_id), CONCAT('U', user_id))) AS dedup_key
    FROM (
        SELECT id, competition_id, problem_id, team_id, user_id,
               ROW_NUMBER() OVER (
                   PARTITION BY competition_id, problem_id,
                                IF(team_id IS NOT NULL, CONCAT('T', team_id), CONCAT('U', user_id))
                   ORDER BY snowflake_id DESC, id DESC) AS rn
        FROM submission
        WHERE competition_id > 0 AND (team_id IS NOT NULL OR user_id IS NOT NULL)
    ) ranked
    WHERE rn = 1
) latest ON latest.id = s.id
JOIN competition c ON c.id = s.competition_id AND c.rule = 'OI'
SET s.oi_dedup_key = latest.dedup_key
WHERE s.oi_dedup_key IS NULL;
