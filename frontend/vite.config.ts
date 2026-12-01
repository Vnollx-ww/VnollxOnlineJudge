import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import path from 'path'

// 生产构建把静态资源指向腾讯云 COS（index.html 仍由服务器提供），开发环境走本地根路径。
const ASSET_BASE_URL = 'https://vnollx-1431221044.cos.ap-chongqing.myqcloud.com/';

// https://vite.dev/config/
export default defineConfig(({ command }) => ({
  base: command === 'build' ? ASSET_BASE_URL : '/',
  plugins: [react()],
  
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },

  // dev 下让 esbuild 预打包 Monaco，避免按需切几百个 module 导致刷新冷启动巨慢。
  // 只预打包实际使用的语言包（C++/Java/Python），不再引入 JSON/CSS/HTML/TS 语言服务。
  optimizeDeps: {
    include: [
      'monaco-editor/esm/vs/editor/editor.api.js',
      'monaco-editor/esm/vs/editor/editor.all.js',
      'monaco-editor/esm/vs/editor/editor.worker.js?worker',
      'monaco-editor/esm/vs/basic-languages/cpp/cpp.contribution.js',
      'monaco-editor/esm/vs/basic-languages/java/java.contribution.js',
      'monaco-editor/esm/vs/basic-languages/python/python.contribution.js',
    ],
  },
  
  build: {
    // 代码分割优化
    rollupOptions: {
      output: {
        // 手动分割代码块：重依赖各自成 chunk，只在真正用到的路由/页签加载。
        // 必须用函数形式：对象形式会让 Vite 的 preload helper 被塞进某个 vendor chunk，
        // 导致入口静态导入该 chunk（例如 630KB 的语法高亮库）。
        manualChunks(id) {
          const p = id.replace(/\\/g, '/');

          // Vite 的 preload helper 必须单独成 chunk：否则 Rollup 会把它并进某个
          // 重依赖 chunk，入口为了拿到 helper 会静态导入整个重 chunk。
          if (p.includes('vite/preload-helper')) return 'preload-helper';

          if (!p.includes('node_modules')) return;

          // React 核心库（首屏）
          if (/\/node_modules\/(react|react-dom|scheduler)\//.test(p)) return 'react-vendor';
          if (/\/node_modules\/react-router(-dom)?\//.test(p)) return 'react-vendor';
          // Markdown 解析 / 清洗（题目、题解、后台题目编辑）
          if (/\/node_modules\/(marked|dompurify)\//.test(p)) return 'markdown-vendor';
          // highlight.js 用于 Markdown 代码块
          if (/\/node_modules\/highlight\.js\//.test(p)) return 'highlight-vendor';
          // 数学公式
          if (/\/node_modules\/katex\//.test(p)) return 'katex-vendor';
          // 提交代码展示（仅提交记录/题目结果面板）
          if (/\/node_modules\/(react-syntax-highlighter|refractor|prismjs|hastscript|hast-util-parse-selector)\//.test(p)) return 'syntax-vendor';
          // 图表（仅排行榜/用户主页/后台统计）
          if (/\/node_modules\/(recharts|react-smooth|victory-vendor|d3-[^/]+)\//.test(p)) return 'charts-vendor';
          // 其他工具库（首屏）
          if (/\/node_modules\/(axios|dayjs)\//.test(p)) return 'utils-vendor';
          return;
        },
        // 优化 chunk 文件名
        chunkFileNames: 'assets/js/[name]-[hash].js',
        entryFileNames: 'assets/js/[name]-[hash].js',
        assetFileNames: 'assets/[ext]/[name]-[hash].[ext]',
      },
    },
    // chunk 大小警告阈值
    chunkSizeWarningLimit: 1000,
    // 压缩配置
    minify: 'terser',
    terserOptions: {
      compress: {
        drop_console: true,
        drop_debugger: true,
      },
    },
    // 启用 CSS 代码分割
    cssCodeSplit: true,
    sourcemap: false,
  },
  
  server: {
    port: 3000,
    hmr: {
      // 让 HMR WebSocket 直接连接，不经过代理
      protocol: 'ws',
      host: 'localhost',
      port: 3000,
    },
    proxy: {
      // WebSocket 代理
      '/ws': {
        target: 'http://localhost:7070',
        changeOrigin: true,
        ws: true,
      },
      // API 请求代理 - 所有 /api/v1/ 开头的请求转发到后端
      '/api/v1': {
        target: 'http://localhost:7070',
        changeOrigin: true,
      },
    },
  },
}))
