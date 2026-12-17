import { cx } from './cx';

export interface SkeletonProps {
  /** Líneas de 24 px aproximando la altura del contenido. */
  rows?: number;
  label?: string;
  className?: string;
}

/** Marcador de carga oculto a lectores, con anuncio «Cargando…». */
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
