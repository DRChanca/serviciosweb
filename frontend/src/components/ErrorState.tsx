import { errorMessage } from '../api/client';
import { cx } from './cx';

export interface ErrorStateProps {
  message?: string;
  error?: unknown;
  onRetry?: () => void;
  className?: string;
}

export function ErrorState({ message, error, onRetry, className }: ErrorStateProps) {
  return (
    <div className={cx('alert', className)} role="alert">
      <div className="row between">
        <span>{message ?? errorMessage(error)}</span>
        {onRetry && (
          <button type="button" className="btn" onClick={onRetry}>
            Reintentar
          </button>
        )}
      </div>
    </div>
  );
}
