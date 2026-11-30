-- 存量库补充 problem.float_tolerance（对应 Problem 实体字段）。
-- 新建库直接使用 create_tables.sql，无需执行本文件。

ALTER TABLE problem
    ADD COLUMN float_tolerance double DEFAULT NULL AFTER checker_file;
