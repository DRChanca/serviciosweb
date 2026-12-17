import { describe, expect, it } from 'vitest';
import {
  compareLocalDateTime,
  dayRangeQuery,
  formatDate,
  formatDateTime,
  formatDuration,
  formatLongDate,
  formatTime,
  fromDateTimeInput,
  inDayRange,
  isFuture,
  minutesBetween,
  nowLocal,
  parseLocalDateTime,
  toDateTimeInput,
  validateDayRange,
} from './dates';

describe('fechas como hora de pared', () => {
  it('acepta segundos y fracciones de 1 a 9 cifras', () => {
    expect(parseLocalDateTime('2027-01-15T10:30')).toMatchObject({ hour: 10, minute: 30, second: 0 });
    expect(parseLocalDateTime('2026-12-14T08:02:11.5')).toMatchObject({ second: 11 });
    expect(parseLocalDateTime('2026-12-14T08:02:11.123456789')).toMatchObject({ hour: 8, minute: 2, second: 11 });
    expect(parseLocalDateTime('2026-12-14T08:02:11.1234567890')).toBeNull();
    expect(parseLocalDateTime('2026-02-30T10:00:00')).toBeNull();
    expect(parseLocalDateTime('2026-12-14T08:02:11Z')).toBeNull();
  });

  it('formatea en es-ES sin desplazar la hora', () => {
    expect(formatDateTime('2027-01-15T10:30:00')).toBe('15/01/2027 10:30');
    expect(formatDateTime('2027-01-01T00:15:00')).toBe('01/01/2027 00:15');
    expect(formatDateTime('2026-12-31T23:59:59.999')).toBe('31/12/2026 23:59');
    expect(formatDate('2027-01-15T10:30:00')).toBe('15/01/2027');
    expect(formatTime('2027-01-15T23:45:00')).toBe('23:45');
    expect(formatLongDate('2027-01-15T23:45:00')).toBe('viernes, 15 de enero de 2027');
    expect(formatDateTime(null)).toBe('—');
  });

  it('convierte desde y hacia datetime-local sin zona ni toISOString', () => {
    expect(toDateTimeInput('2027-01-15T10:30:00')).toBe('2027-01-15T10:30');
    expect(fromDateTimeInput('2027-01-15T10:30')).toBe('2027-01-15T10:30:00');
    expect(fromDateTimeInput('2027-01-15T00:00')).toBe('2027-01-15T00:00:00');
    expect(fromDateTimeInput('')).toBeNull();
    expect(fromDateTimeInput('2027-01-15')).toBeNull();
  });

  it('nowLocal usa los componentes locales del reloj', () => {
    const d = new Date(2027, 0, 15, 23, 30, 5);
    expect(nowLocal(d)).toBe('2027-01-15T23:30:05');
  });

  it('compara y detecta fechas futuras', () => {
    expect(compareLocalDateTime('2027-01-15T10:30', '2027-01-15T10:30:00.000')).toBe(0);
    expect(compareLocalDateTime('2027-01-15T09:00:00', '2027-01-15T10:00:00')).toBeLessThan(0);
    expect(isFuture('2027-01-15T10:31:00', '2027-01-15T10:30:00')).toBe(true);
    expect(isFuture('2027-01-15T10:30:00', '2027-01-15T10:30:00')).toBe(false);
  });

  it('rangos de días inclusivos', () => {
    expect(validateDayRange('', '')).toBeNull();
    expect(validateDayRange('2027-01-15', '')).toBe('Indica ambas fechas');
    expect(validateDayRange('2027-01-15', '2027-01-14')).toBe('Hasta debe ser igual o posterior a Desde');
    expect(dayRangeQuery('2027-01-15', '2027-01-15')).toEqual({ desde: '2027-01-15T00:00:00', hasta: '2027-01-15T23:59:59' });
    expect(dayRangeQuery('', '')).toEqual({});
    expect(inDayRange('2027-01-15T23:59:59.5', '2027-01-15', '2027-01-15')).toBe(true);
    expect(inDayRange('2027-01-16T00:00:00', '2027-01-15', '2027-01-15')).toBe(false);
  });

  it('duración por resta de componentes', () => {
    expect(minutesBetween('2026-12-13T08:05:40', '2026-12-13T15:31:02')).toBe(445);
    expect(formatDuration(445)).toBe('7 h 25 min');
    expect(formatDuration(minutesBetween('2026-12-13T08:05:40', null))).toBe('—');
    // Cruce de cambio de hora en Europa: no debe aplicarse ningún ajuste.
    expect(minutesBetween('2027-03-28T01:30:00', '2027-03-28T03:30:00')).toBe(120);
  });
});
