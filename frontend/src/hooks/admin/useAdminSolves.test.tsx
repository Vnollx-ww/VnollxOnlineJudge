import { act, renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('@/lib', () => ({
  adminSolveApi: {
    list: vi.fn(),
    count: vi.fn(),
    delete: vi.fn(),
    audit: vi.fn(),
  },
}));

vi.mock('react-hot-toast', () => ({
  default: Object.assign(vi.fn(), {
    success: vi.fn(),
    error: vi.fn(),
  }),
}));

import { adminSolveApi } from '@/lib';
import { useAdminSolves } from './useAdminSolves';

const mockedApi = vi.mocked(adminSolveApi, true);

describe('useAdminSolves', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads list and total from server pagination', async () => {
    mockedApi.list.mockResolvedValue({
      code: 200,
      data: [{ id: 1, problemId: 10, name: 'a', title: 't', status: 0 }],
    } as never);
    mockedApi.count.mockResolvedValue({ code: 200, data: 21 } as never);

    const { result } = renderHook(() => useAdminSolves());

    await waitFor(() => expect(result.current.total).toBe(21));
    expect(result.current.solves).toHaveLength(1);
    expect(mockedApi.count).toHaveBeenCalled();
  });

  it('reloads after deleting the last row on a page', async () => {
    mockedApi.list.mockResolvedValue({ code: 200, data: [] } as never);
    mockedApi.count.mockResolvedValue({ code: 200, data: 20 } as never);
    mockedApi.delete.mockResolvedValue({ code: 200, data: null } as never);

    const { result } = renderHook(() => useAdminSolves());
    await waitFor(() => expect(result.current.total).toBe(20));

    act(() => result.current.openConfirm('deleteSolve', 1));
    act(() => result.current.handleConfirm());

    await waitFor(() => expect(mockedApi.delete).toHaveBeenCalledWith(1));
    await waitFor(() => expect(mockedApi.list).toHaveBeenCalledTimes(2));
  });
});
