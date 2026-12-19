import { useEffect, useId, useRef, type FormEvent, type KeyboardEvent, type ReactNode, type RefObject } from 'react';
import { cx } from './cx';

export interface ModalProps {
  open: boolean;
  title: string;
  onClose: () => void;
  onSubmit?: (event: FormEvent<HTMLFormElement>) => void;
  actions?: ReactNode;
  busy?: boolean;
  initialFocusRef?: RefObject<HTMLElement | null>;
  formRef?: RefObject<HTMLFormElement | null>;
  className?: string;
  children?: ReactNode;
}

const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

export function Modal({
  open,
  title,
  onClose,
  onSubmit,
  actions,
  busy,
  initialFocusRef,
  formRef,
  className,
  children,
}: ModalProps) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const openerRef = useRef<HTMLElement | null>(null);
  const titleId = useId();
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;
  const busyRef = useRef(busy);
  busyRef.current = busy;
  const openRef = useRef(open);
  openRef.current = open;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      openerRef.current = document.activeElement instanceof HTMLElement ? document.activeElement : null;
      if (typeof dialog.showModal === 'function') dialog.showModal();
      else dialog.setAttribute('open', '');
      const target =
        initialFocusRef?.current ??
        dialog.querySelector<HTMLElement>('input:not([disabled]), select:not([disabled]), textarea:not([disabled])') ??
        dialog.querySelector<HTMLElement>(FOCUSABLE);
      target?.focus();
    } else if (!open && dialog.open) {
      if (typeof dialog.close === 'function') dialog.close();
      else dialog.removeAttribute('open');
      restoreFocus(openerRef.current);
    }
  }, [open, initialFocusRef]);

  useEffect(() => {
    const dialog = dialogRef.current;
    return () => {
      if (dialog?.open) restoreFocus(openerRef.current);
    };
  }, []);

  const handleKeyDown = (event: KeyboardEvent<HTMLDialogElement>) => {
    if (event.key === 'Escape') {
      event.preventDefault();
      if (!busyRef.current) onCloseRef.current();
      return;
    }
    if (event.key !== 'Tab') return;
    const items = Array.from(dialogRef.current?.querySelectorAll<HTMLElement>(FOCUSABLE) ?? []);
    if (items.length === 0) return;
    const first = items[0];
    const last = items[items.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  };

  const body = (
    <>
      <h2 id={titleId}>{title}</h2>
      {children}
      {actions && <div className="actions">{actions}</div>}
    </>
  );

  return (
    <dialog
      ref={dialogRef}
      className={cx('dialog', className)}
      aria-labelledby={titleId}
      onKeyDown={handleKeyDown}
      onCancel={(e) => e.preventDefault()}
      onClose={() => {
        // El navegador puede cerrar el diálogo por su cuenta (Escape repetido).
        if (openRef.current) onCloseRef.current();
      }}
    >
      {open &&
        (onSubmit ? (
          <form
            ref={formRef}
            className="stack"
            noValidate
            onSubmit={(e) => {
              e.preventDefault();
              if (!busyRef.current) onSubmit(e);
            }}
          >
            {body}
          </form>
        ) : (
          <div className="stack">{body}</div>
        ))}
    </dialog>
  );
}

function restoreFocus(opener: HTMLElement | null) {
  if (opener && opener.isConnected) {
    opener.focus();
    return;
  }
  document.querySelector<HTMLElement>('[data-page-title]')?.focus();
}
