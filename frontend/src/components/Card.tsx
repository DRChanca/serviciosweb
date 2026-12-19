import { useId, type ReactNode } from 'react';
import { cx } from './cx';

export interface CardProps {
  title?: ReactNode;
  actions?: ReactNode;
  featured?: boolean;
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
