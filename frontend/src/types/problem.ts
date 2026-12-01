/** 题目示例输入输出。 */
export interface ProblemExampleItem {
  id?: number;
  input: string;
  output: string;
  sortOrder?: number;
}

/** 题目评论：backend 返回 subcommentList，前端归一化为 children。 */
export interface ProblemComment {
  id: number;
  userId: number;
  username: string;
  userAvatar?: string;
  content: string;
  createTime: string;
  parentId?: number;
  parentUsername?: string;
  subcommentList?: ProblemComment[];
  children?: ProblemComment[];
}

/** 题目提交记录：题库与比赛题目页共用字段。 */
export interface ProblemSubmission {
  id: number;
  problemId: number;
  problemName?: string;
  userName: string;
  language: string;
  status: string;
  createTime: string;
  time?: number | null;
  memory?: number | null;
  code?: string;
  passCount?: number | null;
  testCount?: number | null;
}
