/**
 * 筛选下拉框选项的图标渲染。
 * 状态图标沿用 badges.ts 中的状态色调；语言图标使用官方彩色 Logo。
 * 语言 Logo 来源：Devicon (MIT) https://github.com/devicons/devicon
 */
import type { ReactNode } from 'react';
import {
  CheckCircle2,
  CircleDot,
  Clock,
  Code2,
  FileWarning,
  Hourglass,
  Loader,
  MemoryStick,
  Save,
  TriangleAlert,
  XCircle,
  type LucideIcon,
} from 'lucide-react';
import cLogo from '@/assets/languages/c.svg';
import cppLogo from '@/assets/languages/cpp.svg';
import goLogo from '@/assets/languages/go.svg';
import javaLogo from '@/assets/languages/java.svg';
import javascriptLogo from '@/assets/languages/javascript.svg';
import pythonLogo from '@/assets/languages/python.svg';
import { getJudgeStatusLabel, getJudgeStatusTone, getLanguageTone } from './badges';

/** 评测状态文案 -> 图标（英文枚举会先经 getJudgeStatusLabel 归一为中文） */
const JUDGE_STATUS_ICON: Record<string, LucideIcon> = {
  答案正确: CheckCircle2,
  答案错误: XCircle,
  超时: Clock,
  时间超出限制: Clock,
  内存超限: MemoryStick,
  内存超出限制: MemoryStick,
  运行时错误: TriangleAlert,
  运行错误: TriangleAlert,
  编译错误: FileWarning,
  已保存: Save,
  等待中: Hourglass,
  评测中: Loader,
};

/** 编程语言标识 -> 官方 Logo（键为小写文案/字典值，未收录的语言回退到 Code2 图标） */
const LANGUAGE_LOGO: Record<string, string> = {
  'c++': cppLogo,
  cpp: cppLogo,
  java: javaLogo,
  python: pythonLogo,
  c: cLogo,
  go: goLogo,
  golang: goLogo,
  javascript: javascriptLogo,
  js: javascriptLogo,
};

/** 依次按字典值、展示文案匹配语言 Logo（忽略大小写）。 */
const findLanguageLogo = (label: string, value?: string): string | undefined => {
  const keys = [value, label]
    .filter((key): key is string => Boolean(key))
    .map((key) => key.trim().toLowerCase());
  for (const key of keys) {
    const logo = LANGUAGE_LOGO[key];
    if (logo) return logo;
  }
  return undefined;
};

const LABEL_WRAPPER_CLASS = 'inline-flex min-w-0 max-w-full items-center gap-2';
const LABEL_TEXT_CLASS = 'min-w-0 truncate';
const ICON_CLASS = 'h-4 w-4 shrink-0';

/** 生成评测状态筛选项的 label（图标 + 文本）。 */
export function renderStatusFilterLabel(label: string): ReactNode {
  const normalized = getJudgeStatusLabel(label);
  const Icon = JUDGE_STATUS_ICON[normalized] ?? CircleDot;
  const tone = getJudgeStatusTone(normalized);
  return (
    <span className={LABEL_WRAPPER_CLASS}>
      <Icon className={ICON_CLASS} style={{ color: tone.color }} />
      <span className={LABEL_TEXT_CLASS}>{label}</span>
    </span>
  );
}

/**
 * 生成编程语言选项的 label（官方 Logo + 文本，未收录语言用代码图标兜底）。
 * @param label 展示文案，如字典的 dictLabel
 * @param value 字典值，如 cpp/python/go；与文案不一致时优先按它匹配
 */
export function renderLanguageFilterLabel(label: string, value?: string): ReactNode {
  const logo = findLanguageLogo(label, value);
  return (
    <span className={LABEL_WRAPPER_CLASS}>
      {logo ? (
        <img src={logo} alt="" className={`${ICON_CLASS} object-contain`} draggable={false} />
      ) : (
        <Code2 className={ICON_CLASS} style={{ color: getLanguageTone(label).color }} />
      )}
      <span className={LABEL_TEXT_CLASS}>{label}</span>
    </span>
  );
}
