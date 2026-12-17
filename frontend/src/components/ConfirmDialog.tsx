import { useRef, type ReactNode } from 'react';
import { Button } from './Button';
import { Modal } from './Modal';

export interface ConfirmDialogProps {
  open: boolean;
  /** Pregunta concreta: «¿Eliminar a Ana López?». */
  title: string;
  /** Consecuencias. Para borrados se añade «Esta acción no se puede deshacer.» si `irreversible`. */
  description?: ReactNode;
  /** Verbo concreto: «Eliminar paciente», «Cancelar cita». */
  confirmLabel: string;
  /** Texto de la acción segura. Por defecto «Volver». */
  cancelLabel?: string;
  onConfirm: () => void;
  onClose: () => void;
  /** Mientras es true: botón «…» desactivado y Escape no cierra. */
  busy?: boolean;
  busyLabel?: string;
  /** Error del intento anterior; el diálogo sigue abierto. */
  error?: string | null;
  /** 'danger' (rojo, por defecto) o 'primary'. */
  tone?: 'danger' | 'primary';
  irreversible?: boolean;
}

/** Confirmación con foco inicial en la acción segura. */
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
