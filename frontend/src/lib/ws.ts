import api from './http';

export const wsTicketApi = {
  create: (competitionId?: string | number | null) =>
    api.post<string>('/user/ws-ticket', null, competitionId ? { params: { competitionId } } : undefined),
};
