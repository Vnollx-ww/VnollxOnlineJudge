import { useEffect, useMemo, useRef, useState } from 'react';
import { Loader2 } from 'lucide-react';

// Monaco Editor 类型定义
interface Monaco {
  editor: {
    create: (container: HTMLElement, options: Record<string, unknown>) => MonacoEditor;
    setModelLanguage: (model: unknown, language: string) => void;
    setTheme: (theme: string) => void;
    defineTheme: (themeName: string, themeData: Record<string, unknown>) => void;
  };
  languages: {
    CompletionItemKind: Record<string, number>;
    CompletionItemInsertTextRule: Record<string, number>;
    registerCompletionItemProvider: (
      language: string,
      provider: CompletionProvider
    ) => void;
  };
}

interface MonacoEditor {
  getValue: () => string;
  setValue: (value: string) => void;
  getModel: () => unknown;
  dispose: () => void;
  trigger: (source: string, handlerId: string, payload: unknown) => void;
  addCommand: (keybinding: number, handler: () => void) => void;
  updateOptions: (options: Record<string, unknown>) => void;
  getPosition: () => { lineNumber: number; column: number } | null;
  onDidChangeModelContent: (callback: () => void) => void;
  onDidChangeCursorPosition: (callback: () => void) => void;
}

interface CompletionProvider {
  triggerCharacters: string[];
  provideCompletionItems: () => { suggestions: CompletionItem[] };
}

interface CompletionItem {
  label: string;
  kind: number;
  insertText: string;
  insertTextRules?: number;
  detail?: string;
}

interface CodeEditorProps {
  value?: string;
  onChange?: (value: string) => void;
  language?: string;
  height?: number | string;
  storageKey?: string;
  readOnly?: boolean;
  options?: Record<string, unknown>;
  statusBar?: boolean;
  theme?: 'light' | 'dark';
}

let monacoPromise: Promise<Monaco> | null = null;
let preloadStarted = false;

const loadMonaco = (): Promise<Monaco> => {
  if (monacoPromise) return monacoPromise;

  monacoPromise = import('monaco-editor')
    .then((monaco) => monaco as unknown as Monaco)
    .catch((error) => {
      monacoPromise = null;
      throw error;
    });

  return monacoPromise;
};

/**
 * 预加载 Monaco Editor - 应用启动时调用
 * 直接触发 dynamic import 即可，浏览器会与 React 渲染并行下载/解析 Monaco chunk；
 * 不再走 requestIdleCallback，避免刷新场景下 idle 排队过晚导致编辑器冷启动
 */
export const preloadMonacoEditor = (): void => {
  if (preloadStarted) return;
  preloadStarted = true;
  loadMonaco().catch(() => {});
};

const normalizeLanguage = (lang?: string): string => {
  if (!lang) return 'plaintext';
  if (lang === 'cpp') return 'cpp';
  if (lang === 'python') return 'python';
  if (lang === 'java') return 'java';
  if (lang === 'javascript') return 'javascript';
  return lang;
};

// ---- 浅色主题：配色参考提交记录代码块使用的 oneLight 主题 ----
const ONE_LIGHT_THEME = 'one-light';

const ONE_LIGHT_DEFINITION = {
  base: 'vs',
  inherit: false,
  rules: [
    { token: '', foreground: '383a42' },
    { token: 'comment', foreground: 'a0a1a7', fontStyle: 'italic' },
    { token: 'comment.doc', foreground: 'a0a1a7', fontStyle: 'italic' },
    { token: 'keyword', foreground: 'a626a4' },
    { token: 'keyword.control', foreground: 'a626a4' },
    { token: 'number', foreground: 'b76b01' },
    { token: 'number.float', foreground: 'b76b01' },
    { token: 'number.hex', foreground: 'b76b01' },
    { token: 'constant', foreground: 'b76b01' },
    { token: 'type', foreground: 'b76b01' },
    { token: 'type.identifier', foreground: 'b76b01' },
    { token: 'string', foreground: '50a14f' },
    { token: 'string.escape', foreground: 'e45649' },
    { token: 'regexp', foreground: '50a14f' },
    { token: 'identifier', foreground: '383a42' },
    { token: 'operator', foreground: '4078f2' },
    { token: 'delimiter', foreground: '383a42' },
    { token: 'delimiter.bracket', foreground: '383a42' },
    { token: 'predefined', foreground: '4078f2' },
    { token: 'predefined_types', foreground: '4078f2' },
    { token: 'function', foreground: '4078f2' },
    { token: 'tag', foreground: 'e45649' },
    { token: 'attribute.name', foreground: 'b76b01' },
    { token: 'attribute.value', foreground: '50a14f' },
    { token: 'annotation', foreground: '4078f2' },
  ],
  colors: {
    'editor.background': '#fafafa',
    'editor.foreground': '#383a42',
    'editorLineNumber.foreground': '#9d9e9f',
    'editorLineNumber.activeForeground': '#383a42',
    'editorCursor.foreground': '#4078f2',
    'editor.selectionBackground': '#e5e5e6',
    'editor.inactiveSelectionBackground': '#ececed',
    'editor.lineHighlightBackground': '#f2f2f3',
    'editorIndentGuide.background1': '#e5e5e6',
    'editorIndentGuide.activeBackground1': '#c7c8ca',
    'editorWhitespace.foreground': '#d7d8da',
    'editorBracketMatch.background': '#e5e5e6',
    'editorBracketMatch.border': '#b76b01',
    'editorGutter.background': '#fafafa',
    'editorWidget.background': '#ffffff',
    'editorWidget.border': '#e5e5e6',
    'editorSuggestWidget.background': '#ffffff',
    'editorSuggestWidget.border': '#e5e5e6',
    'editorSuggestWidget.foreground': '#383a42',
    'editorSuggestWidget.selectedBackground': '#ececed',
    'editorSuggestWidget.highlightForeground': '#4078f2',
    'editorHoverWidget.background': '#ffffff',
    'editorHoverWidget.border': '#e5e5e6',
  },
};

let themeDefined = false;

const ensureTheme = (monaco: Monaco) => {
  if (themeDefined) return;
  monaco.editor.defineTheme(ONE_LIGHT_THEME, ONE_LIGHT_DEFINITION);
  themeDefined = true;
};

const resolveTheme = (theme: 'light' | 'dark') => (theme === 'dark' ? 'vs-dark' : ONE_LIGHT_THEME);

// 使用全局变量跟踪 provider 安装状态
let providersInstalled = false;

const ensureProviders = (monaco: Monaco) => {
  if (!monaco) return;
  if (providersInstalled) return;

  const mkKeywordItems = (keywords: string[], kind: number): CompletionItem[] =>
    keywords.map((k) => ({
      label: k,
      kind,
      insertText: k,
    }));

  const { CompletionItemKind, CompletionItemInsertTextRule } = monaco.languages;

  const cppKeywords = [
    'auto', 'bool', 'break', 'case', 'catch', 'char', 'class', 'const', 'continue',
    'default', 'delete', 'do', 'double', 'else', 'enum', 'explicit', 'extern', 'false',
    'float', 'for', 'friend', 'goto', 'if', 'inline', 'int', 'long', 'namespace', 'new',
    'nullptr', 'operator', 'private', 'protected', 'public', 'return', 'short', 'signed',
    'sizeof', 'static', 'struct', 'switch', 'template', 'this', 'throw', 'true', 'try',
    'typedef', 'typename', 'union', 'unsigned', 'using', 'virtual', 'void', 'volatile', 'while',
  ];

  const cppStdlib = [
    'cin', 'cout', 'cerr', 'endl', 'string', 'vector', 'map', 'set', 'unordered_map', 'unordered_set',
    'multiset', 'unordered_multiset', 'multimap', 'unordered_multimap', 'pair', 'tuple', 'queue',
    'priority_queue', 'stack', 'deque', 'list', 'array', 'bitset', 'optional',
    'sort', 'stable_sort', 'reverse', 'find', 'lower_bound', 'upper_bound', 'binary_search',
    'next_permutation', 'prev_permutation', 'unique', 'merge', 'inplace_merge',
    'min', 'max', 'min_element', 'max_element', 'swap', 'abs', 'pow', 'sqrt', 'ceil', 'floor', 'round',
    'gcd', 'lcm', 'accumulate', 'iota', 'partial_sum', 'nth_element',
    'push_back', 'pop_back', 'push', 'pop', 'front', 'back', 'begin', 'end', 'size', 'empty', 'clear',
    'first', 'second', 'insert', 'erase', 'count', 'find', 'emplace', 'emplace_back', 'resize', 'assign',
    'memset', 'memcpy', 'ios', 'sync_with_stdio', 'tie', 'fixed', 'setprecision',
    'long long', 'const int', 'const long long', 'INT_MAX', 'INT_MIN', 'LLONG_MAX', 'LLONG_MIN', 'MOD',
  ];

  const pythonKeywords = [
    'and', 'as', 'assert', 'break', 'class', 'continue', 'def', 'del', 'elif', 'else',
    'except', 'False', 'finally', 'for', 'from', 'global', 'if', 'import', 'in', 'is',
    'lambda', 'None', 'nonlocal', 'not', 'or', 'pass', 'raise', 'return', 'True', 'try',
    'while', 'with', 'yield',
  ];

  const pythonStdlib = [
    'print', 'input', 'int', 'str', 'float', 'list', 'dict', 'set', 'tuple', 'bool',
    'len', 'range', 'enumerate', 'zip', 'map', 'filter', 'sorted', 'reversed',
    'sum', 'min', 'max', 'abs', 'round', 'pow', 'divmod', 'open',
    'sys', 'stdin', 'stdout', 'readline', 'split', 'strip', 'append', 'extend', 'pop',
    'deque', 'Counter', 'defaultdict', 'heapq', 'heappush', 'heappop', 'bisect_left', 'bisect_right',
    'math', 'gcd', 'lcm', 'sqrt', 'ceil', 'floor', 'inf', 'itertools', 'permutations', 'combinations',
    'product', 'accumulate', 'lru_cache',
  ];

  const javaKeywords = [
    'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class',
    'const', 'continue', 'default', 'do', 'double', 'else', 'enum', 'extends', 'final',
    'finally', 'float', 'for', 'goto', 'if', 'implements', 'import', 'instanceof', 'int',
    'interface', 'long', 'native', 'new', 'null', 'package', 'private', 'protected',
    'public', 'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized',
    'this', 'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while',
  ];

  const javaStdlib = [
    'String', 'Integer', 'Long', 'Double', 'Float', 'Boolean', 'Character',
    'System', 'out', 'in', 'println', 'print', 'printf',
    'Scanner', 'nextInt', 'nextLong', 'nextDouble', 'nextLine', 'next', 'hasNext', 'hasNextInt',
    'BufferedReader', 'InputStreamReader', 'StringTokenizer', 'PrintWriter', 'IOException',
    'Arrays', 'Collections', 'ArrayList', 'LinkedList', 'HashMap', 'TreeMap', 'HashSet', 'TreeSet',
    'Queue', 'Deque', 'ArrayDeque', 'PriorityQueue', 'Stack', 'List', 'Map', 'Set',
    'sort', 'binarySearch', 'fill', 'copyOf', 'min', 'max', 'Math', 'abs', 'sqrt', 'pow',
    'StringBuilder', 'append', 'toString', 'length', 'charAt', 'substring',
  ];

  const goKeywords = [
    'break', 'default', 'func', 'interface', 'select', 'case', 'defer', 'go', 'map',
    'struct', 'chan', 'else', 'goto', 'package', 'switch', 'const', 'fallthrough',
    'if', 'range', 'type', 'continue', 'for', 'import', 'return', 'var',
  ];

  const goStdlib = [
    'fmt', 'bufio', 'os', 'sort', 'strings', 'strconv', 'math', 'container/heap',
    'Print', 'Printf', 'Println', 'Fprint', 'Fprintf', 'Fprintln', 'Scan', 'Scanf', 'Scanln',
    'NewReader', 'NewWriter', 'Flush', 'Stdin', 'Stdout', 'Atoi', 'Itoa', 'ParseInt', 'ParseFloat',
    'Ints', 'Slice', 'Search', 'Len', 'Less', 'Swap', 'Append', 'Builder', 'Split', 'TrimSpace',
    'int', 'int64', 'float64', 'string', 'bool', 'byte', 'rune', 'make', 'new', 'append', 'copy',
    'delete', 'len', 'cap', 'panic', 'recover', 'true', 'false', 'nil',
  ];

  const javascriptKeywords = [
    'break', 'case', 'catch', 'class', 'const', 'continue', 'debugger', 'default', 'delete',
    'do', 'else', 'export', 'extends', 'false', 'finally', 'for', 'function', 'if', 'import',
    'in', 'instanceof', 'let', 'new', 'null', 'return', 'super', 'switch', 'this', 'throw',
    'true', 'try', 'typeof', 'undefined', 'var', 'void', 'while', 'with', 'yield', 'async', 'await',
  ];

  const javascriptStdlib = [
    'require', 'fs', 'readFileSync', 'console', 'log', 'Number', 'String', 'BigInt', 'Boolean',
    'Array', 'Map', 'Set', 'WeakMap', 'WeakSet', 'Math', 'JSON', 'parseInt', 'parseFloat',
    'isNaN', 'Infinity', 'push', 'pop', 'shift', 'unshift', 'slice', 'splice', 'sort', 'reverse',
    'map', 'filter', 'reduce', 'forEach', 'includes', 'indexOf', 'join', 'split', 'trim',
    'abs', 'max', 'min', 'floor', 'ceil', 'round', 'sqrt', 'pow',
  ];

  const snippetItems = (lang: string): CompletionItem[] => {
    if (lang === 'cpp') {
      return [
        {
          label: 'cin >>',
          kind: CompletionItemKind.Snippet,
          insertText: 'cin >> ${1:var};',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '标准输入',
        },
        {
          label: 'cout <<',
          kind: CompletionItemKind.Snippet,
          insertText: 'cout << ${1:var} << endl;',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '标准输出',
        },
        {
          label: 'for (i..n)',
          kind: CompletionItemKind.Snippet,
          insertText: 'for (int ${1:i} = 0; ${1:i} < ${2:n}; ${1:i}++) {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'for循环',
        },
        {
          label: 'while loop',
          kind: CompletionItemKind.Snippet,
          insertText: 'while (${1:condition}) {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'while循环',
        },
        {
          label: 'fast io',
          kind: CompletionItemKind.Snippet,
          insertText: 'ios::sync_with_stdio(false);\ncin.tie(nullptr);',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'C++快速输入输出',
        },
        {
          label: 'vector<int>',
          kind: CompletionItemKind.Snippet,
          insertText: 'vector<int> ${1:a}(${2:n});',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'vector数组',
        },
        {
          label: 'sort vector',
          kind: CompletionItemKind.Snippet,
          insertText: 'sort(${1:a}.begin(), ${1:a}.end());',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '排序容器',
        },
        {
          label: 'binary search',
          kind: CompletionItemKind.Snippet,
          insertText: 'int ${1:l} = ${2:0}, ${3:r} = ${4:n - 1};\nwhile (${1:l} <= ${3:r}) {\n\tint mid = ${1:l} + (${3:r} - ${1:l}) / 2;\n\tif (${5:check(mid)}) {\n\t\t$0\n\t} else {\n\t\t\n\t}\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '二分查找模板',
        },
        {
          label: 'bfs queue',
          kind: CompletionItemKind.Snippet,
          insertText: 'queue<${1:int}> q;\nq.push(${2:start});\nwhile (!q.empty()) {\n\tauto u = q.front();\n\tq.pop();\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'BFS队列模板',
        },
        {
          label: 'lambda dfs',
          kind: CompletionItemKind.Snippet,
          insertText: 'auto dfs = [&](auto&& self, int u) -> void {\n\t$0\n};\ndfs(dfs, ${1:root});',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '递归DFS lambda模板',
        },
        {
          label: 'dsu union find',
          kind: CompletionItemKind.Snippet,
          insertText: 'vector<int> fa(${1:n});\niota(fa.begin(), fa.end(), 0);\nauto find = [&](auto&& self, int x) -> int {\n\treturn fa[x] == x ? x : fa[x] = self(self, fa[x]);\n};\nauto unite = [&](int a, int b) {\n\ta = find(find, a);\n\tb = find(find, b);\n\tif (a != b) fa[a] = b;\n};',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '并查集模板',
        },
        {
          label: '#include<bits/stdc++.h>',
          kind: CompletionItemKind.Snippet,
          insertText: '#include<bits/stdc++.h>\nusing namespace std;\n\nint main() {\n\t$0\n\treturn 0;\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'C++模板',
        },
      ];
    }
    if (lang === 'python') {
      return [
        {
          label: 'for i in range(n)',
          kind: CompletionItemKind.Snippet,
          insertText: 'for ${1:i} in range(${2:n}):\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'for循环',
        },
        {
          label: 'def func():',
          kind: CompletionItemKind.Snippet,
          insertText: 'def ${1:func}(${2:args}):\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '定义函数',
        },
        {
          label: 'fast input',
          kind: CompletionItemKind.Snippet,
          insertText: 'import sys\ninput = sys.stdin.readline',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'Python快速输入',
        },
        {
          label: 'read ints',
          kind: CompletionItemKind.Snippet,
          insertText: '${1:a} = list(map(int, input().split()))',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '读取整数列表',
        },
        {
          label: 'for _ in range(t)',
          kind: CompletionItemKind.Snippet,
          insertText: 'for _ in range(int(input())):\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '多组测试',
        },
        {
          label: 'deque bfs',
          kind: CompletionItemKind.Snippet,
          insertText: 'from collections import deque\nq = deque([${1:start}])\nwhile q:\n\tu = q.popleft()\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'BFS队列模板',
        },
        {
          label: 'heapq priority queue',
          kind: CompletionItemKind.Snippet,
          insertText: 'import heapq\npq = []\nheapq.heappush(pq, ${1:item})\nwhile pq:\n\tx = heapq.heappop(pq)\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '优先队列模板',
        },
        {
          label: 'lru_cache dfs',
          kind: CompletionItemKind.Snippet,
          insertText: 'from functools import lru_cache\n\n@lru_cache(None)\ndef dfs(${1:state}):\n\t$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '记忆化搜索模板',
        },
      ];
    }
    if (lang === 'java') {
      return [
        {
          label: 'public static void main',
          kind: CompletionItemKind.Snippet,
          insertText: 'public static void main(String[] args) {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'main方法',
        },
        {
          label: 'FastScanner',
          kind: CompletionItemKind.Snippet,
          insertText: 'static class FastScanner {\n\tprivate final BufferedReader br = new BufferedReader(new InputStreamReader(System.in));\n\tprivate StringTokenizer st;\n\tString next() throws IOException {\n\t\twhile (st == null || !st.hasMoreElements()) st = new StringTokenizer(br.readLine());\n\t\treturn st.nextToken();\n\t}\n\tint nextInt() throws IOException { return Integer.parseInt(next()); }\n\tlong nextLong() throws IOException { return Long.parseLong(next()); }\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'Java快速输入类',
        },
        {
          label: 'BufferedReader main',
          kind: CompletionItemKind.Snippet,
          insertText: 'public class Main {\n\tpublic static void main(String[] args) throws Exception {\n\t\tBufferedReader br = new BufferedReader(new InputStreamReader(System.in));\n\t\tStringTokenizer st = new StringTokenizer(br.readLine());\n\t\t$0\n\t}\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'Java竞赛主类模板',
        },
        {
          label: 'for loop',
          kind: CompletionItemKind.Snippet,
          insertText: 'for (int ${1:i} = 0; ${1:i} < ${2:n}; ${1:i}++) {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'for循环',
        },
        {
          label: 'ArrayList',
          kind: CompletionItemKind.Snippet,
          insertText: 'List<${1:Integer}> ${2:list} = new ArrayList<>();',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'ArrayList声明',
        },
        {
          label: 'PriorityQueue',
          kind: CompletionItemKind.Snippet,
          insertText: 'PriorityQueue<${1:Integer}> ${2:pq} = new PriorityQueue<>();',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '优先队列',
        },
      ];
    }
    if (lang === 'go') {
      return [
        {
          label: 'func main',
          kind: CompletionItemKind.Snippet,
          insertText: 'func main() {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'main函数',
        },
        {
          label: 'bufio scanner',
          kind: CompletionItemKind.Snippet,
          insertText: 'in := bufio.NewReader(os.Stdin)\nout := bufio.NewWriter(os.Stdout)\ndefer out.Flush()\n$0',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'Go快速输入输出',
        },
        {
          label: 'for range',
          kind: CompletionItemKind.Snippet,
          insertText: 'for ${1:i}, ${2:v} := range ${3:arr} {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'range循环',
        },
        {
          label: 'sort.Slice',
          kind: CompletionItemKind.Snippet,
          insertText: 'sort.Slice(${1:a}, func(i, j int) bool {\n\treturn ${1:a}[i] < ${1:a}[j]\n})',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '自定义排序',
        },
      ];
    }
    if (lang === 'javascript') {
      return [
        {
          label: 'read input',
          kind: CompletionItemKind.Snippet,
          insertText: `const fs = require('fs');
const input = fs.readFileSync(0, 'utf8').trim().split(/\\s+/);
let idx = 0;
$0`,
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'Node.js读取输入',
        },
        {
          label: 'next number',
          kind: CompletionItemKind.Snippet,
          insertText: 'const ${1:x} = Number(input[idx++]);',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '读取数字',
        },
        {
          label: 'for loop',
          kind: CompletionItemKind.Snippet,
          insertText: 'for (let ${1:i} = 0; ${1:i} < ${2:n}; ${1:i}++) {\n\t$0\n}',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: 'for循环',
        },
        {
          label: 'array sort number',
          kind: CompletionItemKind.Snippet,
          insertText: '${1:arr}.sort((a, b) => a - b);',
          insertTextRules: CompletionItemInsertTextRule.InsertAsSnippet,
          detail: '数字数组排序',
        },
      ];
    }
    return [];
  };

  const registerFor = (lang: string, keywords: string[], stdlib: string[] = []) => {
    monaco.languages.registerCompletionItemProvider(lang, {
      triggerCharacters: ['.', ':', '#', '<', '>', '_'],
      provideCompletionItems: () => {
        return {
          suggestions: [
            ...mkKeywordItems(keywords, CompletionItemKind.Keyword),
            ...mkKeywordItems(stdlib, CompletionItemKind.Function),
            ...snippetItems(lang),
          ],
        };
      },
    });
  };

  registerFor('cpp', cppKeywords, cppStdlib);
  registerFor('python', pythonKeywords, pythonStdlib);
  registerFor('java', javaKeywords, javaStdlib);
  registerFor('go', goKeywords, goStdlib);
  registerFor('javascript', javascriptKeywords, javascriptStdlib);

  providersInstalled = true;
};

const defaultOptions = {
  automaticLayout: true,
  minimap: { enabled: false },
  fontSize: 14,
  fontFamily: "Consolas, 'Courier New', monospace",
  fontLigatures: false,
  lineNumbers: 'on',
  wordWrap: 'on',
  scrollBeyondLastLine: false,
  renderWhitespace: 'selection',
  tabSize: 4,
  insertSpaces: true,
  smoothScrolling: true,
  cursorBlinking: 'smooth',
  bracketPairColorization: { enabled: true },
  suggestOnTriggerCharacters: true,
  quickSuggestions: { other: true, comments: false, strings: true },
  fixedOverflowWidgets: true,
  padding: { top: 16, bottom: 16, left: 8, right: 8 },
  scrollbar: { horizontal: 'auto', vertical: 'auto' },
  suggest: {
    insertMode: 'insert',
    snippetsPreventQuickSuggestions: false,
    showStatusBar: true,
    preview: true,
  },
};

const CodeEditor: React.FC<CodeEditorProps> = ({
  value,
  onChange,
  language,
  height = 420,
  storageKey,
  readOnly = false,
  options,
  statusBar = true,
  theme = 'light',
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const editorRef = useRef<MonacoEditor | null>(null);
  const monacoRef = useRef<Monaco | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [editorStats, setEditorStats] = useState({ line: 1, column: 1, lines: 1, characters: 0 });

  const monacoLanguage = useMemo(() => normalizeLanguage(language), [language]);

  // 始终持有最新 value，避免初始化 effect 闭包捕获旧值导致刷新后编辑器为空
  const valueRef = useRef(value);
  useEffect(() => {
    valueRef.current = value;
  }, [value]);

  useEffect(() => {
    if (!storageKey) return;
    if (typeof value !== 'string') return;
    try {
      localStorage.setItem(storageKey, value);
    } catch {
      return;
    }
  }, [storageKey, value]);

  // 初始化 Monaco Editor
  useEffect(() => {
    let disposed = false;
    let handleClickOutside: ((e: MouseEvent) => void) | null = null;
    let retryCount = 0;

    const initEditor = async () => {
      try {
        const monaco = await loadMonaco();
        if (disposed) return;

        if (!containerRef.current) {
          if (retryCount++ < 50) {
            setTimeout(initEditor, 100);
          } else {
            setIsLoading(false);
          }
          return;
        }

        monacoRef.current = monaco;
        ensureProviders(monaco);
        ensureTheme(monaco);

        const editor = monaco.editor.create(containerRef.current, {
          value: valueRef.current || '',
          language: monacoLanguage,
          theme: resolveTheme(theme),
          readOnly,
          ...defaultOptions,
          ...options,
        });

        editorRef.current = editor;

        // 编辑器创建过程中 value 可能再次更新（如缓存代码异步加载），此处补一次同步
        if (valueRef.current && editor.getValue() !== valueRef.current) {
          editor.setValue(valueRef.current);
        }

        const refreshStats = () => {
          const text = editor.getValue();
          const position = editor.getPosition();
          setEditorStats({
            line: position?.lineNumber ?? 1,
            column: position?.column ?? 1,
            lines: text ? text.split('\n').length : 1,
            characters: text.length,
          });
        };

        editor.onDidChangeModelContent(() => {
          if (onChange) {
            onChange(editor.getValue());
          }
          refreshStats();
        });
        editor.onDidChangeCursorPosition(refreshStats);
        editor.addCommand(2048 | 49, () => editor.trigger('keyboard', 'editor.action.formatDocument', {}));
        editor.addCommand(2048 | 42, () => editor.trigger('keyboard', 'editor.action.quickCommand', {}));
        refreshStats();

        handleClickOutside = (e: MouseEvent) => {
          if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
            editor.trigger('keyboard', 'hideSuggestWidget', {});
          }
        };
        document.addEventListener('mousedown', handleClickOutside);

        setIsLoading(false);
      } catch (error) {
        console.error('Monaco Editor 加载失败:', error);
        setIsLoading(false);
      }
    };

    const timer = setTimeout(initEditor, 0);

    return () => {
      disposed = true;
      clearTimeout(timer);
      if (handleClickOutside) {
        document.removeEventListener('mousedown', handleClickOutside);
      }
      if (editorRef.current) {
        editorRef.current.dispose();
        editorRef.current = null;
      }
    };
  }, []);

  // 更新编辑器内容
  useEffect(() => {
    if (editorRef.current && value !== editorRef.current.getValue()) {
      editorRef.current.setValue(value || '');
    }
  }, [value]);

  useEffect(() => {
    if (editorRef.current) {
      editorRef.current.updateOptions({
        readOnly,
        ...options,
      });
    }
  }, [readOnly, options]);

  // 更新编辑器语言
  useEffect(() => {
    if (editorRef.current && monacoRef.current) {
      const model = editorRef.current.getModel();
      if (model) {
        monacoRef.current.editor.setModelLanguage(model, monacoLanguage);
      }
    }
  }, [monacoLanguage]);

  useEffect(() => {
    if (monacoRef.current) {
      ensureTheme(monacoRef.current);
      monacoRef.current.editor.setTheme(resolveTheme(theme));
    }
  }, [theme]);

  const isDark = theme === 'dark';

  return (
    <div
      className="relative flex flex-col overflow-hidden"
      style={{
        height: typeof height === 'number' ? `${height}px` : height,
        width: '100%',
        backgroundColor: isDark ? '#1e1e1e' : '#fafafa',
        colorScheme: isDark ? 'dark' : 'light',
      }}
    >
      {/* Monaco Editor 容器 */}
      <div
        ref={containerRef}
        className="min-h-0 flex-1"
        style={{ width: '100%' }}
      />

      {/* 加载覆盖层 */}
      {isLoading && (
        <div
          className="absolute inset-0 backdrop-blur-sm flex items-center justify-center z-10"
          style={{ backgroundColor: isDark ? 'rgba(30, 30, 30, 0.95)' : 'rgba(250, 250, 250, 0.95)' }}
        >
          <div className="text-center">
            <Loader2 className="w-8 h-8 mx-auto animate-spin" style={{ color: 'var(--gemini-accent-strong)' }} />
            <div className="mt-3 text-sm" style={{ color: isDark ? '#cbd5e1' : 'var(--gemini-text-secondary)' }}>
              正在加载代码编辑器...
            </div>
          </div>
        </div>
      )}

      {/* 底部状态栏：固定占位，不再浮在代码上 */}
      {statusBar && !isLoading && (
        <div
          className="flex-none flex h-7 items-center justify-between border-t px-3 text-xs"
          style={{
            backgroundColor: isDark ? '#252526' : '#f6f8fa',
            borderColor: isDark ? 'rgba(255, 255, 255, 0.08)' : '#e5e5e6',
            color: isDark ? '#cbd5e1' : '#6b7280',
          }}
        >
          <span>
            {monacoLanguage.toUpperCase()} · {editorStats.lines} 行 · {editorStats.characters} 字符
          </span>
          <span className="font-mono">
            行 {editorStats.line}, 列 {editorStats.column}
          </span>
        </div>
      )}
    </div>
  );
};

export default CodeEditor;

