# 项目 AI 编程约定

> 本文件对本项目后续所有 AI 编程会话生效。

## 先汇报，再动手（强制）

> description: 任何会产生变更的操作都必须先说明方案并等用户确认，禁止先动手再汇报
> alwaysApply: true

- **只读操作可以直接做**：查看代码、搜索、分析、跑只读诊断、给结论。
- **任何会产生变更的操作，必须先说明「要做什么、影响什么」，等用户确认后再执行**，包括但不限于：
  - 修改/删除/新建代码或配置文件；
  - 启动、关闭、重启浏览器或服务进程；
  - 安装依赖、改系统/浏览器设置、改数据库；
  - git 提交、推送、合并、回滚。
- **禁止先改完/先执行完再汇报**。用户说「看一下/搜索/分析/为什么」时，只做只读调查，不要顺手改代码或重启进程。
- 汇报格式：先给方案与影响面 → 等确认 → 再执行；执行后再汇报结果。

## 后端代码质量

- 禁止循环 SQL、N+1 查询、内存分页。使用批量查询（IN / 批量插入）、预加载（JOIN 或 ORM 的 eager load）、数据库分页（LIMIT/OFFSET 或游标分页）。
- 代码需优雅、高性能、可维护：合理分层、命名清晰、避免重复逻辑、遵循项目既有风格。

## 前端必须先拆结构，禁止堆 page.tsx

> description: 前端必须先拆组件/逻辑/常量，禁止把整页堆进 page.tsx
> alwaysApply: true

编写或改 `frontend/` 时，**一开始就拆文件**。禁止先把 UI、状态、请求、常量和类型全写进 `page.tsx`，等成屎山再拆。

### page.tsx 只做装配

`page.tsx` 只负责：接路由/权限 props、调用页面 hook、拼页面骨架。

禁止在 `page.tsx` 里堆积：大段 JSX 区块、成组 `useState` / `useEffect` / 请求、选项映射、文案表、纯函数、类型定义、第二个及以上组件。

### 按职责落文件（优先同目录）

对照本仓库已有拆法（如 `src/app/admin/` 的同目录组件拆分、`src/hooks/<域>/useXxx.ts`）：

| 内容 | 放到 |
|------|------|
| 独立 UI 区块 / 弹窗 / 表格区 | `components/`（跨页复用则 `src/components/`） |
| 状态、请求、订阅、滚动/筛选闭环 | `hooks/useXxx.ts`（跨页则 `src/hooks/`） |
| 选项、文案、枚举映射、默认值 | `constants.ts` 或同目录 `lib/` |
| 纯函数、格式化、payload 组装 | `helpers/` 或 `lib/` |
| 页面专用类型 | `types.ts` |

新页面先建目录再写入口，不要只丢一个巨大 `page.tsx`。

### 红线

- 新页面或新功能：**先拆再写**，不要「先堆再重构」。
- 改已有巨石 `page.tsx`：**新增代码不准继续往里堆**，抽到同目录新文件后再引用。
- 一个文件出现第二个有意义的组件、或超过一个完整功能区块，立刻拆走。
- 先复用 `src/components/common`、`src/components/ui` 等现成组件，再新写。

```tsx
// ❌ 整页逻辑、常量和多个区块全在 page.tsx
export function FooPage() {
  const [tab, setTab] = useState('a')
  const OPTIONS = [{ id: 'a', label: 'A' }]
  return <div>{/* 筛选 + 表格 + 弹窗全写这里 */}</div>
}

// ✅ page.tsx 只装配
export function FooPage() {
  const vm = useFooPage()
  return (
    <FooPageShell>
      <FooFilterBar {...vm.filter} />
      <FooTable {...vm.table} />
    </FooPageShell>
  )
}
```
