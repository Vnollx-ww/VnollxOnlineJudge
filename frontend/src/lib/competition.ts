import api from './http';

export const competitionApi = {
  list: <T = unknown>() => api.get<T>('/competition/list'),
  get: <T = unknown>(id: string | number | undefined) => api.get<T>(`/competition/${id}`),
  participation: <T = unknown>(id: string | number) => api.get<T>(`/competition/${id}/participation`),
  confirm: (id: string | number | undefined, password: string) => api.post('/competition/confirm', { id, password }),
  access: <T = boolean>(id: string | number | undefined) => api.get<T>(`/competition/${id}/access`),
  ranklistDetail: <T = unknown>(id: string | number | undefined) => api.get<T>('/competition/ranklist-detail', { params: { id } }),
  ranklistSubmissions: <T = unknown>(id: string | number | undefined, userId: string | number) => api.get<T>('/competition/ranklist-submissions', { params: { id, userId } }),
  listProblem: <T = unknown>(id: string | number | undefined) => api.get<T>('/competition/list-problem', { params: { id } }),
  problemDetail: <T = unknown>(competitionId: string | number | undefined, problemId: string | number | undefined) =>
    api.get<T>('/competition/problem-detail', { params: { competitionId, problemId } }),
  judgeIsOpen: (id: string | number | undefined) => api.post('/competition/judgeIsOpen', { id }),
  judgeIsEnd: (id: string | number | undefined) => api.post('/competition/judgeIsEnd', { id }),
  finishStatus: <T = unknown>(id: string | number | undefined) => api.get<T>(`/competition/${id}/finish/status`),
  finish: (id: string | number | undefined) => api.post(`/competition/${id}/finish`),
};
