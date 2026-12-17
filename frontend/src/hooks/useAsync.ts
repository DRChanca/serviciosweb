import { useCallback, useEffect, useRef, useState, type DependencyList } from 'react';
import { isAbortError } from '../api/client';

export interface AsyncState<T> {
  data: T | undefined;
  error: unknown;
  /** Hay una petición en curso (también al recargar con datos previos). */
  loading: boolean;
  /** Primera carga: aún no hay datos ni error. Úsalo para el Skeleton. */
  initialLoading: boolean;
  reload: () => void;
  /** Sustituye los datos locales sin pedir nada (p. ej. tras un PUT que devuelve el recurso). */
  setData: (updater: T | undefined | ((prev: T | undefined) => T | undefined)) => void;
}

/**
 * Carga remota con cancelación. Conserva los datos previos mientras recarga y descarta respuestas
 * antiguas. `load` recibe una AbortSignal que hay que pasar al cliente.
 * Con `enabled: false` no carga (p. ej. falta un id).
 */
export function useAsync<T>(
  load: (signal: AbortSignal) => Promise<T>,
  deps: DependencyList,
  options: { enabled?: boolean } = {},
): AsyncState<T> {
  const enabled = options.enabled ?? true;
  const [data, setData] = useState<T | undefined>(undefined);
  const [error, setError] = useState<unknown>(null);
  const [loading, setLoading] = useState(enabled);
  const [tick, setTick] = useState(0);
  const loadRef = useRef(load);
  loadRef.current = load;

  useEffect(() => {
    if (!enabled) {
      setLoading(false);
      return;
    }
    const controller = new AbortController();
    setLoading(true);
    loadRef
      .current(controller.signal)
      .then((result) => {
        if (controller.signal.aborted) return;
        setData(result);
        setError(null);
      })
      .catch((err: unknown) => {
        if (controller.signal.aborted || isAbortError(err)) return;
        setError(err);
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false);
      });
    return () => controller.abort();
  }, [enabled, tick, ...deps]);

  const reload = useCallback(() => setTick((t) => t + 1), []);

  return {
    data,
    error,
    loading,
    initialLoading: loading && data === undefined && !error,
    reload,
    setData,
  };
}
