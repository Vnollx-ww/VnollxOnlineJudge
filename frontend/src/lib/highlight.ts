import hljs from 'highlight.js/lib/core';
import cpp from 'highlight.js/lib/languages/cpp';
import java from 'highlight.js/lib/languages/java';
import python from 'highlight.js/lib/languages/python';

hljs.registerLanguage('cpp', cpp);
hljs.registerLanguage('java', java);
hljs.registerLanguage('python', python);

/**
 * 全站只保留 C++ / Java / Python 三种语言的高亮，与比赛支持的提交语言一致。
 * 不再引入 highlight.js 的完整包（自带数百种语言，gzip 后约 300 KB）。
 */
const LANGUAGE_ALIASES: Record<string, string> = {
  cpp: 'cpp',
  'c++': 'cpp',
  java: 'java',
  python: 'python',
  py: 'python',
};

/** 界面语言名 / 代码块语言标记 → 高亮语言 ID；不支持的语言返回 undefined。 */
export const resolveHighlightLanguage = (lang?: string): string | undefined => {
  if (!lang) {
    return undefined;
  }
  return LANGUAGE_ALIASES[lang.trim().toLowerCase()];
};

/**
 * 高亮一个 <pre><code> 块。只处理显式声明且受支持的语言，
 * 未标注语言或其他语言的代码块保持原样，避免只注册三种语言时误判。
 */
export const highlightCodeBlock = (block: HTMLElement): void => {
  const match = (block.className || '').match(/language-([\w+#.-]+)/);
  if (!match) {
    return;
  }
  const language = resolveHighlightLanguage(match[1]);
  if (!language || block.dataset.highlighted === 'yes') {
    return;
  }
  block.className = block.className.replace(/language-[\w+#.-]+/, `language-${language}`);
  hljs.highlightElement(block);
};
