import { renderHook, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('@/lib', () => ({
  wsTicketApi: {
    create: vi.fn(),
  },
}));

vi.mock('@/utils/auth', () => ({
  isAuthenticated: () => true,
}));

vi.mock('react-hot-toast', () => ({
  default: Object.assign(vi.fn(), {
    success: vi.fn(),
    error: vi.fn(),
  }),
}));

import { wsTicketApi } from '@/lib';
import { useCompetitionFirstBloodWebSocket } from './useCompetitionFirstBloodWebSocket';

const mockedWsTicket = vi.mocked(wsTicketApi, true);

class MockWebSocket {
  static CONNECTING = 0;
  static OPEN = 1;
  static CLOSING = 2;
  static CLOSED = 3;
  static instances: MockWebSocket[] = [];

  url: string;
  readyState = MockWebSocket.OPEN;
  onopen: (() => void) | null = null;
  onmessage: ((event: { data: string }) => void) | null = null;
  onclose: (() => void) | null = null;
  onerror: (() => void) | null = null;

  constructor(url: string) {
    this.url = url;
    MockWebSocket.instances.push(this);
  }

  send() {}
  close() {
    this.readyState = MockWebSocket.CLOSED;
    this.onclose?.();
  }
}

describe('useCompetitionFirstBloodWebSocket', () => {
  beforeEach(() => {
    MockWebSocket.instances = [];
    vi.stubGlobal('WebSocket', MockWebSocket);
    vi.clearAllMocks();
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('obtains a one-time ticket and connects with competitionId', async () => {
    mockedWsTicket.create.mockResolvedValue({ code: 200, data: 'ticket-1' } as never);

    const { unmount } = renderHook(() => useCompetitionFirstBloodWebSocket(3, true));

    await waitFor(() => expect(mockedWsTicket.create).toHaveBeenCalledWith(3));
    await waitFor(() => expect(MockWebSocket.instances).toHaveLength(1));
    expect(MockWebSocket.instances[0].url).toContain('competitionId=3');
    expect(MockWebSocket.instances[0].url).toContain('ticket=ticket-1');

    unmount();
  });

  it('does not connect when disabled', async () => {
    renderHook(() => useCompetitionFirstBloodWebSocket(3, false));

    await new Promise((resolve) => setTimeout(resolve, 20));
    expect(mockedWsTicket.create).not.toHaveBeenCalled();
    expect(MockWebSocket.instances).toHaveLength(0);
  });
});
