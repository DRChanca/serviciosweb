import type { LocalDate, LocalDateTime } from '../api/types';

// Hora de pared sin zona: no pasar por Date.toISOString() ni por la zona del navegador.

export interface DateTimeParts {
  year: number;
  month: number;
  day: number;
  hour: number;
  minute: number;
  second: number;
}

const DATE_TIME_RE = /^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2})(?:\.(\d{1,9}))?)?)?$/;

const pad = (n: number, size = 2) => String(n).padStart(size, '0');

export function parseLocalDateTime(value: string | null | undefined): DateTimeParts | null {
  if (!value) return null;
  const m = DATE_TIME_RE.exec(value.trim());
  if (!m) return null;
  const parts: DateTimeParts = {
    year: Number(m[1]),
    month: Number(m[2]),
    day: Number(m[3]),
    hour: m[4] ? Number(m[4]) : 0,
    minute: m[5] ? Number(m[5]) : 0,
    second: m[6] ? Number(m[6]) : 0,
  };
  if (parts.month < 1 || parts.month > 12 || parts.day < 1 || parts.day > daysInMonth(parts.year, parts.month)) return null;
  if (parts.hour > 23 || parts.minute > 59 || parts.second > 59) return null;
  return parts;
}

function daysInMonth(year: number, month: number) {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}

export function toLocalDateTime(p: DateTimeParts): LocalDateTime {
  return `${pad(p.year, 4)}-${pad(p.month)}-${pad(p.day)}T${pad(p.hour)}:${pad(p.minute)}:${pad(p.second)}`;
}

export function normalizeLocalDateTime(value: string | null | undefined): LocalDateTime | null {
  const p = parseLocalDateTime(value);
  return p ? toLocalDateTime(p) : null;
}

export function formatDateTime(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  return p ? `${formatDateParts(p)} ${pad(p.hour)}:${pad(p.minute)}` : '—';
}

export function formatDate(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  return p ? formatDateParts(p) : '—';
}

export function formatTime(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  return p ? `${pad(p.hour)}:${pad(p.minute)}` : '—';
}

function formatDateParts(p: DateTimeParts) {
  return `${pad(p.day)}/${pad(p.month)}/${pad(p.year, 4)}`;
}

// Los componentes se tratan como UTC solo para que Intl calcule el día de la semana sin desplazar.
function asUtc(p: DateTimeParts) {
  return new Date(Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute, p.second));
}

export function formatLongDate(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  if (!p) return '—';
  return new Intl.DateTimeFormat('es-ES', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(asUtc(p));
}

export function formatDayMonth(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  if (!p) return '—';
  return new Intl.DateTimeFormat('es-ES', { day: 'numeric', month: 'long', timeZone: 'UTC' }).format(asUtc(p));
}

export function toDateTimeInput(value: string | null | undefined): string {
  const p = parseLocalDateTime(value);
  return p ? `${pad(p.year, 4)}-${pad(p.month)}-${pad(p.day)}T${pad(p.hour)}:${pad(p.minute)}` : '';
}

export function fromDateTimeInput(value: string): LocalDateTime | null {
  if (!value || !value.includes('T')) return null;
  return normalizeLocalDateTime(value);
}

export function toDateInput(value: string | null | undefined): LocalDate {
  const p = parseLocalDateTime(value);
  return p ? `${pad(p.year, 4)}-${pad(p.month)}-${pad(p.day)}` : '';
}

export const datePart = toDateInput;

export function nowLocal(now: Date = new Date()): LocalDateTime {
  return toLocalDateTime({
    year: now.getFullYear(),
    month: now.getMonth() + 1,
    day: now.getDate(),
    hour: now.getHours(),
    minute: now.getMinutes(),
    second: now.getSeconds(),
  });
}

export function todayLocal(now: Date = new Date()): LocalDate {
  return nowLocal(now).slice(0, 10);
}

export function compareLocalDateTime(a: string | null | undefined, b: string | null | undefined): number {
  const na = normalizeLocalDateTime(a);
  const nb = normalizeLocalDateTime(b);
  if (na === nb) return 0;
  if (na === null) return 1;
  if (nb === null) return -1;
  return na < nb ? -1 : 1;
}

export function isFuture(value: string | null | undefined, now: LocalDateTime = nowLocal()): boolean {
  const n = normalizeLocalDateTime(value);
  return n !== null && n > now;
}

export function minutesBetween(from: string | null | undefined, to: string | null | undefined): number | null {
  const a = parseLocalDateTime(from);
  const b = parseLocalDateTime(to);
  if (!a || !b) return null;
  return Math.floor((asUtc(b).getTime() - asUtc(a).getTime()) / 60000);
}

export function formatDuration(minutes: number | null): string {
  if (minutes === null || minutes < 0) return '—';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return h > 0 ? `${h} h ${m} min` : `${m} min`;
}

export const MSG_RANGE_BOTH = 'Indica ambas fechas';
export const MSG_RANGE_ORDER = 'Hasta debe ser igual o posterior a Desde';

export function validateDayRange(desde: LocalDate, hasta: LocalDate): string | null {
  if (!desde && !hasta) return null;
  if (!desde || !hasta) return MSG_RANGE_BOTH;
  if (hasta < desde) return MSG_RANGE_ORDER;
  return null;
}

export function dayRangeQuery(desde: LocalDate, hasta: LocalDate): { desde?: LocalDateTime; hasta?: LocalDateTime } {
  if (!desde || !hasta) return {};
  return { desde: `${desde}T00:00:00`, hasta: `${hasta}T23:59:59` };
}

export function inDayRange(value: string | null | undefined, desde: LocalDate, hasta: LocalDate): boolean {
  const day = datePart(value);
  if (!day) return false;
  if (desde && day < desde) return false;
  if (hasta && day > hasta) return false;
  return true;
}
