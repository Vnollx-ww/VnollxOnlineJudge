import { createRoot } from 'react-dom/client';
import App from './App';
import 'github-markdown-css/github-markdown.css';
import './index.css';

createRoot(document.getElementById('root')!).render(
  // TODO: 开发环境临时关闭 StrictMode，避免 WebSocket 重复连接问题
  // <StrictMode>
    <App />
  // </StrictMode>
);
