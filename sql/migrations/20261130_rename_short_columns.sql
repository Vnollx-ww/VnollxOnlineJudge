-- 将 uid/cid/pid 统一重命名为 user_id/competition_id/problem_id。
-- 执行前请备份 notification / solve / submission / user_tag 表。
-- MySQL 8.0+（RENAME COLUMN / RENAME INDEX）。

ALTER TABLE notification RENAME COLUMN uid TO user_id;
ALTER TABLE notification RENAME INDEX notification_uid_is_read_index TO notification_user_id_is_read_index;

ALTER TABLE solve RENAME COLUMN uid TO user_id;
ALTER TABLE solve RENAME COLUMN pid TO problem_id;

ALTER TABLE submission RENAME COLUMN pid TO problem_id;
ALTER TABLE submission RENAME COLUMN uid TO user_id;
ALTER TABLE submission RENAME COLUMN cid TO competition_id;
ALTER TABLE submission RENAME INDEX submission_cid_pid_status_index TO submission_competition_id_problem_id_status_index;
ALTER TABLE submission RENAME INDEX submission_cid_uid_index TO submission_competition_id_user_id_index;
ALTER TABLE submission RENAME INDEX submission_cid_team_id_index TO submission_competition_id_team_id_index;

ALTER TABLE user_tag RENAME COLUMN uid TO user_id;
ALTER TABLE user_tag RENAME INDEX user_tag_uid_index TO user_tag_user_id_index;
