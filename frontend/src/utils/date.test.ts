import dayjs from 'dayjs';
import { describe, expect, it } from 'vitest';
import {
  formatDate,
  formatDateTime,
  formatDateTimeShort,
  getCompetitionStatus,
  getCompetitionStatusLabel,
} from './date';

describe('date utils', () => {
  it('formats date time values and handles empty values', () => {
    expect(formatDateTime('2026-01-02 03:04:05')).toBe('2026-01-02 03:04:05');
    expect(formatDateTime(null)).toBe('-');
    expect(formatDateTimeShort('2026-01-02 03:04:05')).toBe('2026-01-02 03:04');
    expect(formatDate('2026-01-02 03:04:05')).toBe('2026-01-02');
  });

  it('computes competition status consistently', () => {
    const now = dayjs('2026-01-02 12:00:00');
    expect(getCompetitionStatus('2026-01-02 13:00:00', '2026-01-02 14:00:00', now)).toBe('upcoming');
    expect(getCompetitionStatus('2026-01-02 11:00:00', '2026-01-02 14:00:00', now)).toBe('running');
    expect(getCompetitionStatus('2026-01-02 09:00:00', '2026-01-02 10:00:00', now)).toBe('ended');
    expect(getCompetitionStatus(null, null, now)).toBe('upcoming');
  });

  it('returns matching labels', () => {
    expect(getCompetitionStatusLabel('2099-01-01 00:00:00', '2099-01-02 00:00:00')).toBe('暂未开始');
    expect(getCompetitionStatusLabel('2000-01-01 00:00:00', '2000-01-02 00:00:00')).toBe('已结束');
  });
});
