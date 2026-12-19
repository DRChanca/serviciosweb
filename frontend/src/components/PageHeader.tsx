import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { cx } from './cx';
import { Icon } from './Icon';

export interface PageHeaderProps {
  title: string;
  context?: ReactNode;
  actions?: ReactNode;
  back?: { to: string; label: string };
  documentTitle?: string;
  className?: string;
}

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
