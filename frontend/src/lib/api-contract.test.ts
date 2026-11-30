import { beforeEach, describe, expect, it, vi } from 'vitest';

vi.mock('./http', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn(),
  },
}));

import api from './http';
import { competitionApi } from './competition';
import { commentApi } from './comment';
import { judgeApi } from './judge';
import { problemApi } from './problem';
import { solutionApi } from './solution';
import { submissionApi } from './submission';
import { userApi } from './user';
import { wsTicketApi } from './ws';

const mockedApi = vi.mocked(api, true);

describe('API field contract', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('submit carries problemId/competitionId', () => {
    const payload = { code: 'x', option: 'cpp', problemId: '10', competitionId: '3' };
    judgeApi.submit(payload);
    expect(mockedApi.post).toHaveBeenCalledWith('/judge/submit', payload);
  });

  it('competition problem detail uses competitionId/problemId query', () => {
    competitionApi.problemDetail(3, 10);
    expect(mockedApi.get).toHaveBeenCalledWith('/competition/problem-detail', {
      params: { competitionId: 3, problemId: 10 },
    });
  });

  it('ranklist submissions keeps userId query', () => {
    competitionApi.ranklistSubmissions(3, 7);
    expect(mockedApi.get).toHaveBeenCalledWith('/competition/ranklist-submissions', {
      params: { id: 3, userId: 7 },
    });
  });

  it('ws ticket uses competitionId query', () => {
    wsTicketApi.create(3);
    expect(mockedApi.post).toHaveBeenCalledWith('/user/ws-ticket', null, {
      params: { competitionId: 3 },
    });
  });

  it('comment/problem/solution/user queries use full names', () => {
    commentApi.list(10);
    problemApi.tags(10);
    solutionApi.list(10);
    userApi.getSolvedProblems(7);

    expect(mockedApi.get).toHaveBeenNthCalledWith(1, '/comment/list', { params: { problemId: 10 } });
    expect(mockedApi.get).toHaveBeenNthCalledWith(2, '/problem/tags', { params: { problemId: 10 } });
    expect(mockedApi.get).toHaveBeenNthCalledWith(3, '/solve/list', { params: { problemId: 10 } });
    expect(mockedApi.get).toHaveBeenNthCalledWith(4, '/user/solved-problems', {
      params: { userId: 7 },
    });
  });

  it('submission list uses competitionId/userId filters', () => {
    submissionApi.list({ competitionId: '3', userId: '7' });
    expect(mockedApi.get).toHaveBeenCalledWith('/submission/list', {
      params: { competitionId: '3', userId: '7' },
    });
  });
});
