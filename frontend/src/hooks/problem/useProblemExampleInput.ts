import { useCallback, useEffect, useMemo, useState } from 'react';
import type { ProblemExampleItem } from '@/types/problem';

const normalizeTestText = (text?: string | null) => (text ?? '').replace(/\r\n/g, '\n').trim();

/** 程序输入区状态：示例载入、自定义输入与匹配判断，题库与比赛题目页共用。 */
export const useProblemExampleInput = (
  examples: ProblemExampleItem[] | undefined,
  resetKey?: string | number | null,
) => {
  const [exampleInputs, setExampleInputs] = useState<Record<number, string>>({});
  const [activeExampleTab, setActiveExampleTab] = useState(0);
  const [modifiedExamples, setModifiedExamples] = useState<Record<number, boolean>>({});

  useEffect(() => {
    if (examples?.length) {
      setExampleInputs(
        examples.reduce<Record<number, string>>((acc, example, index) => {
          acc[index] = example.input || '';
          return acc;
        }, {}),
      );
      setActiveExampleTab(0);
      setModifiedExamples({});
    } else {
      setExampleInputs({});
      setActiveExampleTab(0);
    }
    // 仅在切题时重置；题目示例对象更新不覆盖用户正在编辑的输入
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [resetKey]);

  const currentExample = useMemo(() => {
    if (examples?.length && activeExampleTab < examples.length) {
      return {
        input: examples[activeExampleTab].input,
        output: examples[activeExampleTab].output,
        index: activeExampleTab,
      };
    }
    return null;
  }, [examples, activeExampleTab]);

  const currentTestInput = exampleInputs[activeExampleTab] ?? '';

  const matchedExample = useMemo(() => {
    if (!examples?.length) return null;
    const normalizedInput = normalizeTestText(currentTestInput);
    return examples.find((example) => normalizeTestText(example.input) === normalizedInput) ?? null;
  }, [currentTestInput, examples]);

  const isCustomTest = useMemo(() => {
    if (!examples?.length || !currentExample) return false;
    return normalizeTestText(currentTestInput) !== normalizeTestText(currentExample.input);
  }, [currentTestInput, currentExample, examples?.length]);

  const handleTestInputChange = useCallback((value: string) => {
    setExampleInputs((prev) => ({ ...prev, [activeExampleTab]: value }));
    if (currentExample && normalizeTestText(value) !== normalizeTestText(currentExample.input)) {
      setModifiedExamples((prev) => ({ ...prev, [activeExampleTab]: true }));
    } else {
      setModifiedExamples((prev) => ({ ...prev, [activeExampleTab]: false }));
    }
  }, [currentExample, activeExampleTab]);

  const loadExampleInput = useCallback((i: number) => {
    if (!examples?.[i]) return;
    setActiveExampleTab(i);
    setExampleInputs((prev) => ({ ...prev, [i]: examples[i].input || '' }));
    setModifiedExamples((prev) => ({ ...prev, [i]: false }));
  }, [examples]);

  return {
    exampleInputs,
    setExampleInputs,
    activeExampleTab,
    setActiveExampleTab,
    modifiedExamples,
    setModifiedExamples,
    currentExample,
    currentTestInput,
    matchedExample,
    isCustomTest,
    handleTestInputChange,
    loadExampleInput,
  };
};
