import dayjs, { type Dayjs } from 'dayjs';

export type CompetitionStatus = 'upcoming' | 'running' | 'ended';

export const formatDateTime = (value?: string | number | Date | null): string =>
  value ? dayjs(value).format('YYYY-MM-DD HH:mm:ss') : '-';

export const formatDateTimeShort = (value?: string | number | Date | null): string =>
  value ? dayjs(value).format('YYYY-MM-DD HH:mm') : '-';

export const formatDate = (value?: string | number | Date | null): string =>
  value ? dayjs(value).format('YYYY-MM-DD') : '-';

export const getCompetitionStatus = (
  beginTime?: string | null,
  endTime?: string | null,
  now: Dayjs = dayjs(),
): CompetitionStatus => {
  if (!beginTime || !endTime) return 'upcoming';
  const begin = dayjs(beginTime);
  const end = dayjs(endTime);
  if (now.isBefore(begin)) return 'upcoming';
  if (now.isAfter(end)) return 'ended';
  return 'running';
};

export const getCompetitionStatusLabel = (
  beginTime?: string | null,
  endTime?: string | null,
): string => {
  switch (getCompetitionStatus(beginTime, endTime)) {
    case 'upcoming':
      return '暂未开始';
    case 'running':
      return '进行中';
    default:
      return '已结束';
  }
};
