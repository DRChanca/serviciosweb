import { useId, type ReactNode } from 'react';
import { cx } from './cx';

export interface CardProps {
  title?: ReactNode;
  /** Botones o enlaces a la derecha del título. */
  actions?: ReactNode;
  /** Bloque destacado menta (próxima cita…). */
  featured?: boolean;
  /** Marca la región como actualizándose (aria-busy). */
  busy?: boolean;
  className?: string;
  children?: ReactNode;
}

export function Card({ title, actions, featured, busy, className, children }: CardProps) {
  const id = useId();
  return (
    <section
      className={cx('card stack', featured && 'feature', className)}
      aria-labelledby={title ? id : undefined}
      aria-busy={busy || undefined}
    >
      {(title || actions) && (
        <div className="row between">
          {title && <h2 id={id}>{title}</h2>}
          {actions && <div className="row tight">{actions}</div>}
        </div>
      )}
      {children}
    </section>
  );
}
