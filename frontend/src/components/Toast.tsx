import { createContext, useCallback, useContext, useMemo, useRef, useState, type ReactNode } from 'react';

interface ToastItem {
  id: number;
  message: string;
  tone: 'success' | 'error';
}

export interface ToastApi {
  /** Éxito: sustantivo y participio («Cita creada»). Desaparece a los 4 s. */
  success: (message: string) => void;
  /** Error persistente hasta que se cierra. */
  error: (message: string) => void;
}

const ToastContext = createContext<ToastApi | null>(null);
const SUCCESS_MS = 4000;

export function ToastProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<ToastItem[]>([]);
  const nextId = useRef(1);

  const dismiss = useCallback((id: number) => setItems((list) => list.filter((t) => t.id !== id)), []);

  const push = useCallback(
    (message: string, tone: ToastItem['tone']) => {
      const id = nextId.current++;
      setItems((list) => [...list.filter((t) => t.message !== message), { id, message, tone }]);
      if (tone === 'success') window.setTimeout(() => dismiss(id), SUCCESS_MS);
    },
    [dismiss],
  );

  const api = useMemo<ToastApi>(
    () => ({ success: (m) => push(m, 'success'), error: (m) => push(m, 'error') }),
    [push],
  );

  return (
    <ToastContext.Provider value={api}>
      {children}
      <div className="toasts">
        <div role="status" aria-live="polite" className="toasts-region">
          {items
            .filter((t) => t.tone === 'success')
            .map((t) => (
              <Toast key={t.id} message={t.message} onDismiss={() => dismiss(t.id)} />
            ))}
        </div>
        <div role="alert" className="toasts-region">
          {items
            .filter((t) => t.tone === 'error')
            .map((t) => (
              <Toast key={t.id} message={t.message} tone="error" onDismiss={() => dismiss(t.id)} />
            ))}
        </div>
      </div>
    </ToastContext.Provider>
  );
}

export function Toast({
  message,
  onDismiss,
  tone = 'success',
}: {
  message: string;
  onDismiss: () => void;
  tone?: 'success' | 'error';
}) {
  return (
    <div className={tone === 'error' ? 'toast toast-error' : 'toast'}>
      <span>{message}</span>
      <button type="button" className="toast-close" onClick={onDismiss} aria-label="Cerrar aviso">
        ×
      </button>
    </div>
  );
}

export function useToast(): ToastApi {
  const value = useContext(ToastContext);
  if (!value) throw new Error('useToast debe usarse dentro de <ToastProvider>');
  return value;
}
