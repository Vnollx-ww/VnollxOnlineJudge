import { renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('react-router-dom', () => ({
  useNavigate: () => vi.fn(),
}));

vi.mock('@/lib', () => ({
  statsApi: {
    problemCount: vi.fn(),
    userCount: vi.fn(),
    submissionCount: vi.fn(),
    competitionCount: vi.fn(),
  },
}));

vi.mock('@/utils/auth', () => ({
  isAuthenticated: () => false,
}));

import { statsApi } from '@/lib';
import { useHome } from './useHome';

const mockedStats = vi.mocked(statsApi, true);

describe('useHome', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(console, 'error').mockImplementation(() => undefined);
  });

  it('renders real statistics on success', async () => {
    mockedStats.problemCount.mockResolvedValue({ code: 200, data: 12 } as never);
    mockedStats.userCount.mockResolvedValue({ code: 200, data: 34 } as never);
    mockedStats.submissionCount.mockResolvedValue({ code: 200, data: 56 } as never);
    mockedStats.competitionCount.mockResolvedValue({ code: 200, data: 7 } as never);

    const { result } = renderHook(() => useHome());

    await waitFor(() => expect(result.current.stats.problemCount).toBe(12));
    expect(result.current.stats).toEqual({
      problemCount: 12,
      userCount: 34,
      submissionCount: 56,
      competitionCount: 7,
    });
  });

  it('does not fall back to fake statistics on failure', async () => {
    mockedStats.problemCount.mockRejectedValue(new Error('down'));
    mockedStats.userCount.mockRejectedValue(new Error('down'));
    mockedStats.submissionCount.mockRejectedValue(new Error('down'));
    mockedStats.competitionCount.mockRejectedValue(new Error('down'));

    const { result } = renderHook(() => useHome());

    await waitFor(() => expect(console.error).toHaveBeenCalled());
    expect(result.current.stats).toEqual({
      problemCount: 0,
      userCount: 0,
      submissionCount: 0,
      competitionCount: 0,
    });
  });
});
