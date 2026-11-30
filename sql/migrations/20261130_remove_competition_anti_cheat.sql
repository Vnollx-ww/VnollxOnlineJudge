-- 删除比赛防作弊功能产生的数据库对象。
-- 执行前请备份 competition / permission / role_permission，以及可能存在的两张防作弊表。
-- 回滚只能依赖备份。

DROP TABLE IF EXISTS competition_anti_cheat_event;
DROP TABLE IF EXISTS competition_anti_cheat_summary;

ALTER TABLE competition DROP COLUMN anti_cheat_mode;

DELETE rp FROM role_permission rp
    JOIN permission p ON p.id = rp.permission_id
WHERE p.code IN ('competition:anti_cheat_view', 'competition:anti_cheat_review');

DELETE FROM permission
WHERE code IN ('competition:anti_cheat_view', 'competition:anti_cheat_review');

-- 执行后重启后端或清理 Redis 的 user:permissions:* / user:roles:* 缓存。
