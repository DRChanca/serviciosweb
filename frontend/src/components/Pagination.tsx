export interface PaginationProps {
  /** Página actual, empezando en 1. */
  page: number;
  /** Número total de elementos. */
  total: number;
  pageSize: number;
  onChange: (page: number) => void;
  label?: string;
}

/** Anterior · «2 de 4» · Siguiente. No se muestra si solo hay una página. */
export function Pagination({ page, total, pageSize, onChange, label = 'Paginación' }: PaginationProps) {
  const pages = Math.max(1, Math.ceil(total / pageSize));
  if (pages <= 1) return null;
  return (
    <nav className="row between" aria-label={label}>
      <button type="button" className="btn" disabled={page <= 1} onClick={() => onChange(page - 1)}>
        Anterior
      </button>
      <span aria-live="polite">
        Página {page} de {pages}
      </span>
      <button type="button" className="btn" disabled={page >= pages} onClick={() => onChange(page + 1)}>
        Siguiente
      </button>
    </nav>
  );
}
