import type { EstadoTratamiento, Rol, TipoProfesional } from '../api/types';

export const ROL_LABEL: Record<Rol, string> = {
  PACIENTE: 'Paciente',
  MEDICO: 'Médico',
  ENFERMERO: 'Enfermero/a',
};

export const TIPO_LABEL: Record<TipoProfesional, string> = {
  MEDICO: 'Médico',
  ENFERMERO: 'Enfermero/a',
};

export const ESTADO_LABEL: Record<EstadoTratamiento, string> = {
  EN_CURSO: 'En curso',
  PARADO: 'Parado',
  FINALIZADO: 'Finalizado',
};

const euros = new Intl.NumberFormat('es-ES', {
  style: 'currency',
  currency: 'EUR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
  useGrouping: 'always',
});

/** `1.234,56 €` (agrupa también los miles de 4 cifras). */
export function formatEuros(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(value)) return '—';
  return euros.format(value);
}

/** Collator es-ES para ordenar textos. */
export const collator = new Intl.Collator('es-ES', { sensitivity: 'base', numeric: true });

/** Subcadena sin distinguir mayúsculas, conservando acentos (como el backend). */
export function includesText(haystack: string, needle: string): boolean {
  const q = needle.trim().toLocaleLowerCase('es-ES');
  return q === '' || haystack.toLocaleLowerCase('es-ES').includes(q);
}
