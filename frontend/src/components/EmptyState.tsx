import type { ReactNode } from 'react';
import { cx } from './cx';

export interface EmptyStateProps {
  title: string;
  description?: ReactNode;
  action?: ReactNode;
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
