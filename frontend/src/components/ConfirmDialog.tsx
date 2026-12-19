import { useRef, type ReactNode } from 'react';
import { Button } from './Button';
import { Modal } from './Modal';

export interface ConfirmDialogProps {
  open: boolean;
  title: string;
  description?: ReactNode;
  confirmLabel: string;
  cancelLabel?: string;
  onConfirm: () => void;
  onClose: () => void;
  busy?: boolean;
  busyLabel?: string;
  error?: string | null;
  tone?: 'danger' | 'primary';
  irreversible?: boolean;
}

export function ConfirmDialog({
  open,
  title,
  description,
  confirmLabel,
  cancelLabel = 'Volver',
  onConfirm,
  onClose,
  busy = false,
  busyLabel = 'Procesando…',
  error,
  tone = 'danger',
  irreversible = tone === 'danger',
}: ConfirmDialogProps) {
  const cancelRef = useRef<HTMLButtonElement>(null);
  return (
    <Modal
      open={open}
      title={title}
      onClose={onClose}
      busy={busy}
      initialFocusRef={cancelRef}
      actions={
        <>
          <Button ref={cancelRef} onClick={onClose} disabled={busy}>
            {cancelLabel}
          </Button>
          <Button variant={tone} onClick={onConfirm} loading={busy} loadingText={busyLabel}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      {description && <div className="stack tight">{description}</div>}
      {irreversible && <p>Esta acción no se puede deshacer.</p>}
      {error && (
        <div className="alert" role="alert">
          {error}
        </div>
      )}
    </Modal>
  );
}
