// 用户相关类型
export interface User {
  id: number;
  name: string;
  identity: 'USER' | 'ADMIN' | 'SUPER_ADMIN' | 'TEACHER';
  email?: string;
  avatar?: string;
  signature?: string;
  acCount?: number;
  submitCount?: number;
  rating?: number;
  createTime?: string;
}

export interface UserInfo {
  id: string | null;
  name: string | null;
  identity: string | null;
}

// API 响应类型（与后端 Result 保持一致）
export interface ApiResponse<T = unknown> {
  code: number;
  msg?: string;
  data: T;
}

// WebSocket 消息类型（后端推送字段以实际 JSON 为准）
export interface JudgeMessage {
  type?: 'status' | 'result' | 'error' | 'complete';
  submissionId?: number;
  snowflakeId?: string;
  status?: string;
  /** 后端根据 status 生成的面向用户的中文描述，前端直接展示 */
  description?: string;
  testcaseId?: number;
  time?: number;
  memory?: number;
  message?: string;
  errorInfo?: string | null;
  passCount?: number | null;
  testCount?: number | null;
  /** 仅普通题目页（非比赛）非 AC 时由后端推送：失败用例输入 */
  caseInput?: string | null;
  /** 仅普通题目页（非比赛）非 AC 时由后端推送：失败用例期望输出（已截断） */
  caseExpected?: string | null;
  /** 仅普通题目页（非比赛）非 AC 时由后端推送：用户程序实际输出（已截断） */
  actualOutput?: string | null;
}
