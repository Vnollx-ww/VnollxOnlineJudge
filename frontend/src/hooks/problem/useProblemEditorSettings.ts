import { useCallback, useEffect, useMemo, useState } from 'react';
import type { OnlineIdeSettings } from '@/components/editor/online-ide-toolbar';

/** 题目编辑器设置与全屏状态，题库与比赛题目页共用。 */
export const useProblemEditorSettings = () => {
  const [ideSettings, setIdeSettings] = useState<OnlineIdeSettings>({ fontSize: 14, wordWrap: true, theme: 'light' });
  const [isEditorFullscreen, setIsEditorFullscreen] = useState(false);

  const editorOptions = useMemo(
    () => ({
      fontSize: ideSettings.fontSize,
      wordWrap: ideSettings.wordWrap ? 'on' : 'off',
    }),
    [ideSettings],
  );

  const toggleEditorFullscreen = useCallback(() => {
    if (!isEditorFullscreen) {
      document.documentElement.requestFullscreen();
      setIsEditorFullscreen(true);
    } else {
      document.exitFullscreen();
      setIsEditorFullscreen(false);
    }
  }, [isEditorFullscreen]);

  useEffect(() => {
    const handleFullscreenChange = () => {
      if (!document.fullscreenElement) setIsEditorFullscreen(false);
    };
    document.addEventListener('fullscreenchange', handleFullscreenChange);
    return () => document.removeEventListener('fullscreenchange', handleFullscreenChange);
  }, []);

  return {
    ideSettings,
    setIdeSettings,
    isEditorFullscreen,
    setIsEditorFullscreen,
    toggleEditorFullscreen,
    editorOptions,
  };
};
