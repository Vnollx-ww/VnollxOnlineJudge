import { useCallback, useEffect, useRef, useState } from 'react';
import { fetchDictWithCache, readCachedDict } from '@/lib';

export interface LanguageOption {
  label: string;
  value: string;
  template: string;
}

interface DictData {
  dictLabel: string;
  dictValue: string;
}

const languageTemplates: Record<string, string> = {
  cpp: `#include <bits/stdc++.h>\nusing namespace std;\n\nint main() {\n\n    // 请在此处编写你的代码\n\n    return 0;\n}\n`,
  python: `# 请在此处编写你的代码\ndef main():\n    pass\n\nif __name__ == "__main__":\n    main()\n`,
  java: `import java.io.*;\nimport java.util.*;\n\npublic class Main {\n    public static void main(String[] args) throws Exception {\n        // 请在此处编写你的代码\n    }\n}\n`,
};

export const getLanguageTemplate = (language: string) =>
  languageTemplates[language] ||
  languageTemplates[language.toLowerCase()] || '';

const buildSubmitLanguageOptions = (data?: DictData[]) => {
  const options = (data || [])
    .map((item) => {
      const value = item.dictValue || item.dictLabel;
      const template = getLanguageTemplate(value);
      return { label: item.dictLabel, value, template };
    })
    .filter((item) => item.label && item.value);
  return options;
};

const readSavedLanguage = (storageKey?: string) => {
  if (!storageKey) return '';
  try {
    return localStorage.getItem(storageKey) || '';
  } catch {
    return '';
  }
};

const saveLanguage = (storageKey: string | undefined, language: string) => {
  if (!storageKey || !language) return;
  try {
    localStorage.setItem(storageKey, language);
  } catch {
    // 隐私模式等场景忽略写入失败
  }
};

/** 提交语言字典：本地缓存优先、后台 revalidate；按题目缓存用户选择的语言。 */
export const useSubmitLanguages = (storageKey?: string) => {
  const [languageOptions, setLanguageOptions] = useState<LanguageOption[]>([]);
  const [language, setLanguageState] = useState(() => readSavedLanguage(storageKey));
  const languageRef = useRef(language);
  const storageKeyRef = useRef(storageKey);

  useEffect(() => {
    languageRef.current = language;
    storageKeyRef.current = storageKey;
  }, [language, storageKey]);

  const setLanguage = useCallback((next: string) => {
    setLanguageState(next);
    saveLanguage(storageKey, next);
  }, [storageKey]);

  // 同一页面内切换题目时，storageKey 变化后恢复该题缓存的语言；
  // 该题还没有记录时，把当前语言作为它的初始偏好保存下来。
  useEffect(() => {
    const saved = readSavedLanguage(storageKey);
    if (saved) {
      // 切换题目后从 localStorage 恢复该题语言，属于与外部存储同步
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setLanguageState(saved);
      return;
    }
    if (storageKey && languageRef.current) saveLanguage(storageKey, languageRef.current);
  }, [storageKey]);

  useEffect(() => {
    let cancelled = false;
    const apply = (data: DictData[] | null | undefined) => {
      if (cancelled || !data || !data.length) return;
      const nextOptions = buildSubmitLanguageOptions(data);
      if (!nextOptions.length) return;
      setLanguageOptions(nextOptions);
      const current = languageRef.current;
      const next = nextOptions.some((item) => item.value === current)
        ? current
        : nextOptions[0].value;
      setLanguageState(next);
      saveLanguage(storageKeyRef.current, next);
    };
    // 命中 localStorage 缓存就立即就位，避免刷新时等接口才出语言/模板
    apply(readCachedDict('SUBMIT_LANGUAGE') as DictData[] | null);
    // 后台 revalidate
    fetchDictWithCache('SUBMIT_LANGUAGE')
      .then((data) => apply(data as DictData[] | null))
      .catch((error) => console.error('加载提交语言字典失败:', error));
    return () => {
      cancelled = true;
    };
  }, []);

  return { language, setLanguage, languageOptions };
};
