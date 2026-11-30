import { renderHook, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const { navigate } = vi.hoisted(() => ({ navigate: vi.fn() }));

vi.mock('react-router-dom', () => ({
  useParams: () => ({ id: '1' }),
  useNavigate: () => navigate,
}));

vi.mock('@/lib', () => ({
  notificationApi: {
    info: vi.fn(),
    read: vi.fn(),
    delete: vi.fn(),
  },
}));

vi.mock('@/utils/auth', () => ({
  isAuthenticated: () => true,
}));

vi.mock('@/components', () => ({
  confirm: vi.fn(),
}));

vi.mock('react-hot-toast', () => ({
  default: Object.assign(vi.fn(), {
    success: vi.fn(),
    error: vi.fn(),
  }),
}));

import { notificationApi } from '@/lib';
import { useNotificationDetail } from './useNotificationDetail';

const mockedApi = vi.mocked(notificationApi, true);

describe('useNotificationDetail', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads detail once and does not loop', async () => {
    mockedApi.info.mockResolvedValue({
      code: 200,
      data: { id: 1, title: 't', description: 'd', is_read: false, createTime: '2026-01-01 00:00:00' },
    } as never);

    const { result } = renderHook(() => useNotificationDetail());

    await waitFor(() => expect(mockedApi.info).toHaveBeenCalledTimes(1));
    await waitFor(() => expect(result.current.notification?.id).toBe(1));

    await new Promise((resolve) => setTimeout(resolve, 50));
    expect(mockedApi.info).toHaveBeenCalledTimes(1);
  });
});
