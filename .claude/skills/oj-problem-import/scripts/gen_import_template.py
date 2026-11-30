#!/usr/bin/env python3
"""OJ 题目导入模板：生成题面元数据、测试数据 zip、导入 SQL 和 manifest。

使用方式：复制本文件到临时目录，按需修改 PROBLEMS 列表和对应的生成函数，然后运行：
    python -I gen_import_template.py
"""
import heapq
import json
import random
import zipfile
from bisect import bisect_left
from collections import deque
from pathlib import Path

BASE = Path(__file__).resolve().parent
DATA_DIR = BASE / "data"
random.seed(20261130)


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def line_ints(values) -> str:
    return " ".join(str(v) for v in values)


# ---------------- 测试数据 ----------------

def gen_ab():
    pairs = [
        (1, 2),
        (-5, 8),
        (0, 0),
        (10 ** 9, 10 ** 9),
        (-10 ** 9, -10 ** 9),
        (123456789, -987654321),
    ]
    for _ in range(2):
        pairs.append((random.randint(-10 ** 9, 10 ** 9), random.randint(-10 ** 9, 10 ** 9)))
    return [(f"{a} {b}\n", f"{a + b}\n") for a, b in pairs]


def gen_bisect():
    cases = []

    def make(arr, queries):
        inp = f"{len(arr)} {len(queries)}\n" + line_ints(arr) + "\n" + "\n".join(map(str, queries)) + "\n"
        answers = []
        for x in queries:
            idx = bisect_left(arr, x)
            answers.append(str(idx + 1) if idx < len(arr) and arr[idx] == x else "-1")
        return inp, "\n".join(answers) + "\n"

    cases.append(make([1, 2, 2, 4, 5], [2, 3, 5]))
    cases.append(make([10], [10, 5, 0]))
    cases.append(make([7, 7, 7, 7, 7, 7], [7, 6]))

    arr = sorted(random.randint(1, 30) for _ in range(20))
    cases.append(make(arr, [random.randint(1, 30) for _ in range(15)]))

    arr = sorted(random.randint(1, 10 ** 9) for _ in range(5000))
    queries = [random.choice(arr) if random.random() < 0.5 else random.randint(1, 10 ** 9) for _ in range(5000)]
    cases.append(make(arr, queries))

    n = 200000
    arr = sorted(random.randint(1, 10 ** 9) for _ in range(n))
    queries = [random.choice(arr) if i % 2 == 0 else random.randint(1, 10 ** 9) for i in range(n)]
    cases.append(make(arr, queries))
    return cases


def window_max(arr, k):
    dq = deque()
    result = []
    for i, value in enumerate(arr):
        while dq and arr[dq[-1]] <= value:
            dq.pop()
        dq.append(i)
        if dq[0] <= i - k:
            dq.popleft()
        if i >= k - 1:
            result.append(arr[dq[0]])
    return result


def gen_window():
    cases = []

    def make(arr, k):
        return f"{len(arr)} {k}\n" + line_ints(arr) + "\n", line_ints(window_max(arr, k)) + "\n"

    cases.append(make([1, 3, -1, -3, 5, 3, 6, 7], 3))
    cases.append(make([42], 1))
    cases.append(make([6, 5, 4, 3, 2, 1], 2))
    cases.append(make([-5, -1, -3, -2, -4], 2))
    cases.append(make([random.randint(-10 ** 9, 10 ** 9) for _ in range(100000)], 1000))
    arr = [random.randint(-10 ** 9, 10 ** 9) for _ in range(50)]
    cases.append(make(arr, len(arr)))
    return cases


def knapsack(items, capacity):
    dp = [0] * (capacity + 1)
    for weight, value in items:
        for j in range(capacity, weight - 1, -1):
            candidate = dp[j - weight] + value
            if candidate > dp[j]:
                dp[j] = candidate
    return dp[capacity]


def gen_knapsack():
    cases = []

    def make(items, capacity):
        inp = f"{len(items)} {capacity}\n" + "".join(f"{w} {v}\n" for w, v in items)
        return inp, f"{knapsack(items, capacity)}\n"

    cases.append(make([(1, 2), (2, 4), (3, 4), (4, 5)], 5))
    cases.append(make([(5, 7)], 10))
    cases.append(make([(1, 10)] * 10, 5))
    cases.append(make([(random.randint(1, 10), random.randint(0, 100)) for _ in range(10)], 50))
    cases.append(make([(random.randint(1, 100), random.randint(0, 10 ** 9)) for _ in range(100)], 10000))
    cases.append(make([(1, random.randint(0, 10 ** 9)) for _ in range(100)], 100))
    cases.append(make([(random.randint(1, 200), random.randint(0, 10 ** 9)) for _ in range(50)], 200))
    return cases


def dijkstra(n, edges):
    adjacency = [[] for _ in range(n + 1)]
    for u, v, w in edges:
        adjacency[u].append((v, w))
    infinity = 10 ** 30
    dist = [infinity] * (n + 1)
    dist[1] = 0
    heap = [(0, 1)]
    while heap:
        d, u = heapq.heappop(heap)
        if d != dist[u]:
            continue
        for v, w in adjacency[u]:
            nd = d + w
            if nd < dist[v]:
                dist[v] = nd
                heapq.heappush(heap, (nd, v))
    return -1 if dist[n] >= infinity else dist[n]


def gen_dijkstra():
    cases = []

    def make(n, edges):
        inp = f"{n} {len(edges)}\n" + "".join(f"{u} {v} {w}\n" for u, v, w in edges)
        return inp, f"{dijkstra(n, edges)}\n"

    cases.append(make(4, [(1, 2, 1), (1, 3, 4), (2, 3, 2), (2, 4, 7), (3, 4, 1)]))
    cases.append(make(1, []))
    cases.append(make(3, [(1, 2, 5)]))
    cases.append(make(5, [(1, 2, 1), (2, 3, 1), (3, 4, 1), (4, 5, 1), (1, 5, 100), (1, 3, 2)]))
    cases.append(make(6, [(1, 3, 0), (3, 4, 0), (4, 6, 0), (1, 2, 5), (2, 6, 9)]))

    n = 50000
    edges = [(i, i + 1, random.randint(0, 5)) for i in range(1, n)]
    while len(edges) < 150000:
        u = random.randint(1, n)
        v = random.randint(1, n)
        if u != v:
            edges.append((u, v, random.randint(0, 10 ** 9)))
    cases.append(make(n, edges))
    return cases


PROBLEMS = [
    {
        "id": 1,
        "title": "A+B Problem",
        "difficulty": "简单",
        "tags": ["数学", "模拟"],
        "time_limit": 1000,
        "memory_limit": 256,
        "description": (
            "给定两个整数 a 和 b，请计算它们的和。\n\n"
            "数据范围：-10^9 ≤ a, b ≤ 10^9。"
        ),
        "input_format": "一行两个整数 a 和 b，用一个空格分隔。",
        "output_format": "输出一个整数，表示 a + b 的值。",
        "hint": "结果可能超出 32 位整数范围，请使用 64 位整数保存。",
        "examples": 2,
        "generator": gen_ab,
    },
    {
        "id": 2,
        "title": "有序数组中的第一次出现",
        "difficulty": "简单",
        "tags": ["二分查找", "数组"],
        "time_limit": 1000,
        "memory_limit": 256,
        "description": (
            "给定一个长度为 n 的非递减整数序列 a，以及 q 次询问。每次询问给出一个整数 x，"
            "请输出 x 在序列中第一次出现的位置（位置从 1 开始编号）；如果 x 不存在，输出 -1。\n\n"
            "数据范围：\n"
            "- 1 ≤ n, q ≤ 2 × 10^5\n"
            "- 1 ≤ a_i ≤ 10^9，且 a_1 ≤ a_2 ≤ … ≤ a_n\n"
            "- 1 ≤ x ≤ 10^9"
        ),
        "input_format": (
            "第一行包含两个整数 n 和 q，分别表示序列长度和询问次数。\n\n"
            "第二行包含 n 个整数 a_1, a_2, …, a_n，保证序列非递减。\n\n"
            "接下来 q 行，每行一个整数 x，表示一次询问。"
        ),
        "output_format": "输出 q 行，每行一个整数，表示对应询问的答案。",
        "hint": "序列中可能包含重复元素；直接线性扫描在最坏情况下会超时，建议使用二分查找。",
        "examples": 2,
        "generator": gen_bisect,
    },
    {
        "id": 3,
        "title": "滑动窗口最大值",
        "difficulty": "中等",
        "tags": ["滑动窗口", "单调队列", "队列"],
        "time_limit": 2000,
        "memory_limit": 256,
        "description": (
            "给定一个长度为 n 的整数数组 a 和一个正整数 k。有一个大小为 k 的窗口从数组最左端开始，"
            "每次向右移动一个位置，直到窗口右端到达数组末尾。请依次输出每个窗口中的最大值。\n\n"
            "数据范围：\n"
            "- 1 ≤ k ≤ n ≤ 2 × 10^5\n"
            "- -10^9 ≤ a_i ≤ 10^9"
        ),
        "input_format": (
            "第一行包含两个整数 n 和 k。\n\n"
            "第二行包含 n 个整数 a_1, a_2, …, a_n，相邻整数之间用一个空格分隔。"
        ),
        "output_format": (
            "输出一行，包含 n - k + 1 个整数，依次表示每个窗口中的最大值，相邻整数之间用一个空格分隔。"
        ),
        "hint": "逐个窗口扫描的时间复杂度为 O(nk)，可能超时。可以使用单调队列把每次移动的代价降到 O(1)。",
        "examples": 2,
        "generator": gen_window,
    },
    {
        "id": 4,
        "title": "0/1 背包",
        "difficulty": "中等",
        "tags": ["动态规划"],
        "time_limit": 1000,
        "memory_limit": 256,
        "description": (
            "有 n 件物品和一个容量为 W 的背包。第 i 件物品的重量为 w_i，价值为 v_i。"
            "每件物品最多只能选择一次，且选择物品的总重量不能超过背包容量。求可以获得的最大总价值。\n\n"
            "数据范围：\n"
            "- 1 ≤ n ≤ 100\n"
            "- 1 ≤ W ≤ 10000\n"
            "- 1 ≤ w_i ≤ W\n"
            "- 0 ≤ v_i ≤ 10^9"
        ),
        "input_format": (
            "第一行包含两个整数 n 和 W，分别表示物品数量和背包容量。\n\n"
            "接下来 n 行，每行包含两个整数 w_i 和 v_i，表示第 i 件物品的重量和价值。"
        ),
        "output_format": "输出一个整数，表示最大总价值。",
        "hint": "总价值可能超过 32 位整数范围。可以令 dp[j] 表示容量为 j 时能获得的最大价值。",
        "examples": 2,
        "generator": gen_knapsack,
    },
    {
        "id": 5,
        "title": "单源最短路径",
        "difficulty": "困难",
        "tags": ["图", "堆（优先队列）"],
        "time_limit": 2000,
        "memory_limit": 512,
        "description": (
            "给定一个包含 n 个顶点和 m 条有向边的图，每条边的权值均为非负整数，顶点编号为 1 到 n。"
            "请计算从顶点 1 出发到顶点 n 的最短路径长度；如果无法从 1 到达 n，输出 -1。\n\n"
            "数据范围：\n"
            "- 1 ≤ n, m ≤ 2 × 10^5\n"
            "- 1 ≤ u, v ≤ n\n"
            "- 0 ≤ w ≤ 10^9\n"
            "- 图中可能存在重边和自环。"
        ),
        "input_format": (
            "第一行包含两个整数 n 和 m，分别表示顶点数和边数。\n\n"
            "接下来 m 行，每行包含三个整数 u、v、w，表示存在一条从 u 到 v 的权值为 w 的有向边。"
        ),
        "output_format": "输出一个整数，表示从顶点 1 到顶点 n 的最短路径长度；如果不可达，输出 -1。",
        "hint": "边权非负，可以使用 Dijkstra 算法配合优先队列。路径长度可能超过 32 位整数范围，请使用 64 位整数。",
        "examples": 2,
        "generator": gen_dijkstra,
    },
]


def sql_literal(value):
    if value is None:
        return "NULL"
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''") + "'"


def main():
    DATA_DIR.mkdir(parents=True, exist_ok=True)
    manifest = []
    sql = ["SET NAMES utf8mb4;", "START TRANSACTION;"]

    for problem in PROBLEMS:
        pid = problem["id"]
        cases = problem["generator"]()
        case_dir = DATA_DIR / str(pid)
        case_dir.mkdir(parents=True, exist_ok=True)
        for index, (inp, out) in enumerate(cases, start=1):
            write_text(case_dir / f"{index}.in", inp)
            write_text(case_dir / f"{index}.out", out)

        zip_path = BASE / f"{pid}.zip"
        with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
            for index in range(1, len(cases) + 1):
                zf.write(case_dir / f"{index}.in", f"{index}.in")
                zf.write(case_dir / f"{index}.out", f"{index}.out")

        sql.append(
            "INSERT INTO problem (id, title, description, time_limit, memory_limit, difficulty, "
            "datazip, judge_mode, checker_file, hint, input_format, output_format, "
            "submit_count, pass_count, open, version, snake_id) VALUES ("
            f"{pid}, {sql_literal(problem['title'])}, {sql_literal(problem['description'])}, "
            f"{problem['time_limit']}, {problem['memory_limit']}, {sql_literal(problem['difficulty'])}, "
            f"{sql_literal(f'{pid}.zip')}, 'standard', NULL, {sql_literal(problem['hint'])}, "
            f"{sql_literal(problem['input_format'])}, {sql_literal(problem['output_format'])}, "
            f"0, 0, 1, 1, {202611300000000000 + pid});"
        )

        example_rows = []
        for order in range(problem["examples"]):
            inp, out = cases[order]
            sql.append(
                "INSERT INTO problem_example (problem_id, input, output, sort_order, is_public) VALUES ("
                f"{pid}, {sql_literal(inp.rstrip(chr(10)))}, {sql_literal(out.rstrip(chr(10)))}, {order}, 1);"
            )
            example_rows.append({"input": inp.rstrip("\n"), "output": out.rstrip("\n")})

        for tag in problem["tags"]:
            sql.append(
                "INSERT INTO problem_tag (problem_id, tag_name, create_time) VALUES ("
                f"{pid}, {sql_literal(tag)}, NOW());"
            )

        manifest.append(
            {
                "id": pid,
                "title": problem["title"],
                "difficulty": problem["difficulty"],
                "tags": problem["tags"],
                "time_limit": problem["time_limit"],
                "memory_limit": problem["memory_limit"],
                "cases": len(cases),
                "zip": zip_path.name,
                "examples": example_rows,
            }
        )

    sql.append("COMMIT;")
    write_text(BASE / "import.sql", "\n".join(sql) + "\n")
    write_text(BASE / "manifest.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")

    for item in manifest:
        print(f"#{item['id']} {item['title']} [{item['difficulty']}] cases={item['cases']} tags={','.join(item['tags'])}")


if __name__ == "__main__":
    main()
