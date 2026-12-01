// highlight.js 的语言子模块在 package exports 中没有类型声明，这里补上。
declare module 'highlight.js/lib/languages/cpp' {
  import type { LanguageFn } from 'highlight.js';
  const language: LanguageFn;
  export default language;
}

declare module 'highlight.js/lib/languages/java' {
  import type { LanguageFn } from 'highlight.js';
  const language: LanguageFn;
  export default language;
}

declare module 'highlight.js/lib/languages/python' {
  import type { LanguageFn } from 'highlight.js';
  const language: LanguageFn;
  export default language;
}
