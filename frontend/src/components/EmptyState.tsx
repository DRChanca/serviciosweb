import type { ReactNode } from 'react';
import { cx } from './cx';

export interface EmptyStateProps {
  /** «Aún no hay pacientes», «Sin resultados», «No tienes citas hoy»… */
  title: string;
  description?: ReactNode;
  /** Acción principal (ButtonLink, Button o enlace). */
  action?: ReactNode;
  /** Nivel del encabezado. h2 si va suelto en la página, h3 dentro de una Card con título. */
  as?: 'h2' | 'h3' | 'p';
  className?: string;
}

export function EmptyState({ title, description, action, as: Heading = 'h3', className }: EmptyStateProps) {
  return (
    <div className={cx('empty stack', className)}>
      <Heading className="empty-title">{title}</Heading>
      {description && <p className="muted">{description}</p>}
      {action}
    </div>
  );
}
