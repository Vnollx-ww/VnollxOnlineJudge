import api from './http';

export const solutionApi = {
  list: <T = unknown>(problemId: string | number | undefined) => api.get<T>('/solve/list', { params: { problemId } }),
  detail: <T = unknown>(id: string | number | undefined) => api.get<T>('/solve/detail', { params: { id } }),
  create: <T = unknown>(payload: Record<string, unknown>) => api.post<T>('/solve/create', payload),
};
