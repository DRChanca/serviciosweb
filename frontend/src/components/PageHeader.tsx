import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { cx } from './cx';
import { Icon } from './Icon';

export interface PageHeaderProps {
  title: string;
  /** Línea superior en mayúsculas (.eyebrow): «Área profesional», la fecha… */
  context?: ReactNode;
  actions?: ReactNode;
  /** Enlace de vuelta en detalles: { to: '/pacientes', label: 'Pacientes' }. */
  back?: { to: string; label: string };
  /** Título de la pestaña si difiere del h1. */
  documentTitle?: string;
  className?: string;
}

/** Cabecera de página con el único h1. Fija el título del documento y recibe el foco al navegar. */
export function PageHeader({ title, context, actions, back, documentTitle, className }: PageHeaderProps) {
  useDocumentTitle(documentTitle ?? title);
  return (
    <div className={cx('page-header', className)}>
      <div className="stack tight">
        {back && (
          <Link className="back-link" to={back.to}>
            <Icon name="back" />
            {back.label}
          </Link>
        )}
        {context && <div className="eyebrow">{context}</div>}
        <h1 tabIndex={-1} data-page-title>
          {title}
        </h1>
      </div>
      {actions && <div className="actions">{actions}</div>}
    </div>
  );
}
