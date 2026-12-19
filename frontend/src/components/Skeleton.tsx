import { cx } from './cx';

export interface SkeletonProps {
  rows?: number;
  label?: string;
  className?: string;
}

export function Skeleton({ rows = 3, label = 'Cargando…', className }: SkeletonProps) {
  return (
    <div className={cx('stack tight', className)}>
      <span className="sr-only" role="status">
        {label}
      </span>
      {Array.from({ length: rows }, (_, i) => (
        <div key={i} className="skeleton" aria-hidden="true" />
      ))}
    </div>
  );
}
