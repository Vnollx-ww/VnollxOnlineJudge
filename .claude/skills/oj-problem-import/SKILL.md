---
name: oj-problem-import
description: 向 Vnollx Online Judge 导入题目：编写 Markdown 题面、生成测试数据并上传 MinIO、写入 MySQL 的 problem/problem_example/problem_tag，并校验判题数据格式。用户提到“加题目”“导入题目”“造测试数据”“上传 MinIO”“题库”时使用本 skill。
---

# OJ 题目导入（Vnollx Online Judge）

## 0. 边界与确认

- **先方案、后执行**：涉及改 MySQL、写 MinIO、改表结构，按项目 `CLAUDE.md` 先汇报方案与影响面，用户确认后再动手。
- **题面来源**：不要原样复制网上有版权的题面。自拟题面，或使用用户明确提供/授权的内容。
- **先备份**：导入前导出 `problem` / `problem_example` / `problem_tag`。
- 所有 SQL 文件用 UTF-8，执行时带 `SET NAMES utf8mb4;`，避免中文乱码。

## 1. 固定环境（本地）

| 组件 | 地址 / 容器 | 说明 |
|------|-------------|------|
| MySQL | 容器 `vnollxoj-mysql`，`localhost:3308`，`root/rootpassword`，库 `vnollxonlinejudge` | 建表脚本 `sql/create_tables.sql` |
| MinIO | 容器 `vnollxoj-minio`，`http://localhost:9000`，`minioadmin/minioadmin` | 桶 `problem`，对象名 `{problemId}.zip` |
| 后端 | `localhost:7070` | `go-judge.minio-bucket=problem`，`minio-prefix=""` |
| 判题数据 | `JudgeDataService` | 每次按 `problemId + problem.version` 下载 `problem/{id}.zip`，解压后按 `1.in/1.out`、`2.in/2.out`… 顺序读取 |

- MinIO 容器自带 `mc`：`docker exec vnollxoj-minio sh -c "mc alias set local http://localhost:9000 minioadmin minioadmin"`。
- 之后用 `docker exec -i vnollxoj-minio mc pipe local/problem/{id}.zip < {id}.zip` 上传。

## 2. 数据模型

### problem（题目主表）
必填/关键字段：
- `id`：自增主键，测试数据 zip 名依赖它。
- `title`、`description`、`input_format`、`output_format`、`hint`：**Markdown 文本**，前端用 `renderMarkdown` 渲染。
- `time_limit`（ms）、`memory_limit`（MB）。
- `difficulty`：`简单` / `中等` / `困难`。
- `judge_mode`：`standard` 或 `special`。
- `datazip`：固定为 `{id}.zip`。
- `open`：`1` 公开。
- `version`：初始 `1`；**更新测试数据后必须 +1**，否则判题缓存不会刷新。
- `snake_id`：唯一 bigint。
- 旧字段 `input_example` / `output_example` 已废弃，样例统一写 `problem_example`。
- `checker_file`：仅 special judge 使用，对象名 `{id}_checker.cpp`。

### problem_example（公开样例）
`problem_id`、`input`、`output`、`sort_order`（从 0 开始）、`is_public=1`。

### problem_tag / tag
- `problem_tag(problem_id, tag_name, create_time)` 是题目与标签的关联。
- 标签名必须存在于 `tag` 表；先查：`SELECT name FROM tag;`，没有则先插入标签。
- 常见标签：数组、字符串、哈希表、动态规划、数学、排序、贪心、深度优先搜索、二分查找、广度优先搜索、树、图、堆（优先队列）、模拟、滑动窗口、单调队列等。

### 缺失列排查
`Problem` 实体包含 `float_tolerance`，但旧本地库可能没有该列，查询会报 `Unknown column 'float_tolerance'`。缺列时：

```sql
ALTER TABLE vnollxonlinejudge.problem
  ADD COLUMN float_tolerance double NULL COMMENT '浮点误差容忍值' AFTER checker_file;
```

## 3. 导入流程

### 3.1 准备题面
为每道题定义：`id`、标题、难度、标签、时限/内存、Markdown 的描述/输入格式/输出格式/提示、公开样例。

题面写法建议：
- 描述里写清任务与数据范围，不重复前端已有的“题目描述/输入格式”标题。
- 输入/输出格式单独写。
- 提示里可写算法方向与 32/64 位注意事项。

### 3.2 生成测试数据
- 每组测试点：`{序号}.in` 和 `{序号}.out`，序号从 1 连续，不能断号。
- 打包成 zip，**文件名必须是 `{problemId}.zip`，文件在 zip 根目录**（不能套子目录）。
- 每题建议 6~10 组，覆盖：样例、边界、特殊值、随机、大数据。
- 用参考程序生成输出，避免手算出错。
- 可用 `scripts/gen_import_template.py` 作为生成模板（纯 Python 标准库，生成数据、zip、导入 SQL、manifest）。
- 执行生成脚本时用 `python -I <script>`，避免当前目录的模块干扰。

### 3.3 备份
```bash
docker exec vnollxoj-mysql mysqldump -uroot -prootpassword --default-character-set=utf8mb4 \
  vnollxonlinejudge problem problem_example problem_tag > backups/problem_tables_before_import.sql
```

### 3.4 写入 MySQL
- 推荐显式指定 `id`（先确认 `problem` 表为空或 ID 不冲突），这样 zip 命名与 SQL 可提前确定。
- 用一个事务文件导入：

```sql
SET NAMES utf8mb4;
START TRANSACTION;
INSERT INTO problem (id, title, description, time_limit, memory_limit, difficulty,
  datazip, judge_mode, checker_file, hint, input_format, output_format,
  submit_count, pass_count, open, version, snake_id)
VALUES (1, '...', '...', 1000, 256, '简单', '1.zip', 'standard', NULL, '...', '...', '...', 0, 0, 1, 1, 202611300000000001);
INSERT INTO problem_example (problem_id, input, output, sort_order, is_public) VALUES (1, '...', '...', 0, 1);
INSERT INTO problem_tag (problem_id, tag_name, create_time) VALUES (1, '数学', NOW());
COMMIT;
```

执行：
```bash
docker exec -i vnollxoj-mysql mysql -uroot -prootpassword --default-character-set=utf8mb4 \
  -D vnollxonlinejudge < import.sql
```

SQL 字符串转义：`'` → `''`，`\` → `\\`。Markdown 内避免多余反斜杠。

### 3.5 上传 MinIO
```bash
docker exec vnollxoj-minio sh -c "mc alias set local http://localhost:9000 minioadmin minioadmin"
docker exec -i vnollxoj-minio mc pipe local/problem/1.zip < 1.zip
```

### 3.6 验证
1. 数据库：
```sql
SELECT id,title,difficulty,time_limit,memory_limit,judge_mode,open,version,datazip,float_tolerance
FROM problem ORDER BY id;
SELECT problem_id, COUNT(*) FROM problem_example GROUP BY problem_id;
SELECT problem_id, GROUP_CONCAT(tag_name) FROM problem_tag GROUP BY problem_id;
```
2. 用实体全部列跑一次 SELECT，确认没有缺列（尤其 `float_tolerance`）。
3. MinIO 对象与本地 zip 的 MD5 一致：
```bash
docker exec vnollxoj-minio sh -c "mc ls local/problem"
docker exec vnollxoj-minio sh -c "mc cat local/problem/1.zip" | md5sum
md5sum 1.zip
```
4. 抽查 zip 结构：根目录 `1.in/1.out`、`2.in/2.out`…。
5. 登录前台打开 `/problems`，提交一次样例代码验证判题链路。首次判题会自动从 MinIO 下载数据。

## 4. 常见问题

- **中文乱码**：导入/查询都带 `--default-character-set=utf8mb4`，SQL 首行 `SET NAMES utf8mb4;`。数据库里出现 `ç­”æ¡ˆ` 这类双重编码时，用 `CONVERT(BINARY(CONVERT(col USING latin1)) USING utf8mb4)` 修复。
- **Unknown column 'float_tolerance'**：按 2 节 ALTER 补列。
- **判题找不到数据**：检查对象名是否 `{id}.zip`、桶是否 `problem`、zip 内是否为根目录且序号连续。
- **改了测试数据但判题没更新**：`problem.version` 必须递增，旧缓存按版本隔离。
- **特殊判题**：`judge_mode='special'`，上传 `{id}_checker.cpp` 并写 `checker_file`。
- **ID 冲突**：显式 ID 前先 `SELECT id FROM problem ORDER BY id;`，或改为插入后取 `LAST_INSERT_ID()` 再生成 zip。
- **大量/大文件**：zip 用压缩；判题下载是整包，控制单题数据量。

## 5. 参考资产

- `scripts/gen_import_template.py`：题目元数据 + 测试数据生成 + zip 打包 + 导入 SQL + manifest 的一体化模板。
  复制到临时目录后修改 `PROBLEMS` 列表与各题生成函数，运行 `python -I gen_import_template.py`。
