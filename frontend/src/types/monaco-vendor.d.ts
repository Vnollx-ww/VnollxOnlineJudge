// monaco-editor 的 editor.all 是纯副作用入口（注册编辑器功能），包内未提供 .d.ts。
// 这里补一个空声明，供按需引入时通过类型检查。
declare module 'monaco-editor/esm/vs/editor/editor.all.js';
