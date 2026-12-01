import type { FC } from 'react';
import { createPortal } from 'react-dom';
import { Minimize2 } from 'lucide-react';
import CodeEditor from '@/components/editor/code-editor';

interface FullscreenCodeEditorProps {
  open: boolean;
  onExit: () => void;
  value: string;
  onChange: (value: string) => void;
  language: string;
  options: Record<string, unknown>;
  theme: 'light' | 'dark';
}

/** 全屏代码编辑器浮层，题库与比赛题目页共用。 */
const FullscreenCodeEditor: FC<FullscreenCodeEditorProps> = ({
  open,
  onExit,
  value,
  onChange,
  language,
  options,
  theme,
}) => {
  if (!open) return null;

  const handleExit = async () => {
    await document.exitFullscreen?.().catch(() => undefined);
    onExit();
  };

  return createPortal(
    <div className="fixed inset-0 z-[99999]" style={{ backgroundColor: 'var(--gemini-surface)' }}>
      <button
        onClick={handleExit}
        className="absolute bottom-4 right-4 z-[100000] px-4 py-2 rounded-full transition-colors"
        style={{ backgroundColor: 'var(--gemini-accent)', color: 'var(--gemini-accent-text)' }}
      >
        <Minimize2 className="w-4 h-4 inline mr-2" />
        退出全屏
      </button>
      <CodeEditor
        value={value}
        onChange={onChange}
        language={language}
        height="100vh"
        options={options}
        theme={theme}
      />
    </div>,
    document.body,
  );
};

export default FullscreenCodeEditor;
