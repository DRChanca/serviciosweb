import type { EstadoTratamiento, TipoProfesional } from '../api/types';
import { ESTADO_LABEL, TIPO_LABEL } from '../lib/format';
import { cx } from './cx';

export type BadgeTone = 'active' | 'paused' | 'info' | 'neutral';

const KNOWN: Record<string, { label: string; tone: BadgeTone }> = {
  EN_CURSO: { label: ESTADO_LABEL.EN_CURSO, tone: 'active' },
  PARADO: { label: ESTADO_LABEL.PARADO, tone: 'paused' },
  FINALIZADO: { label: ESTADO_LABEL.FINALIZADO, tone: 'neutral' },
  MEDICO: { label: TIPO_LABEL.MEDICO, tone: 'info' },
  ENFERMERO: { label: TIPO_LABEL.ENFERMERO, tone: 'active' },
  DENTRO: { label: 'Dentro', tone: 'active' },
};

export interface BadgeProps {
  /** Valor de enum (EN_CURSO, PARADO, FINALIZADO, MEDICO, ENFERMERO, DENTRO) o texto libre. */
  value: EstadoTratamiento | TipoProfesional | 'DENTRO' | (string & {});
  /** Fuerza el tono para textos libres («Vinculada» → active). */
  tone?: BadgeTone;
  className?: string;
}

/** Insignia con texto (el estado nunca se transmite solo con color). */
export function Badge({ value, tone, className }: BadgeProps) {
  const known = KNOWN[value];
  const finalTone = tone ?? known?.tone ?? 'neutral';
  return (
    <span className={cx('badge', finalTone !== 'neutral' && `badge-${finalTone}`, className)}>{known?.label ?? value}</span>
  );
}
