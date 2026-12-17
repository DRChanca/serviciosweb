import { useMemo, useState } from 'react';
import { collator } from '../lib/format';

export type SortDir = 'asc' | 'desc';
export interface SortState<K extends string = string> {
  key: K;
  dir: SortDir;
}

type Getter<T> = (row: T) => string | number | null | undefined;

/**
 * Orden local reversible. `getters` dice qué valor ordena cada columna.
 * Textos con collator es-ES; números por valor; vacíos al final.
 */
export function useSort<T, K extends string>(
  rows: readonly T[],
  getters: Record<K, Getter<T>>,
  initial: SortState<K>,
) {
  const [sort, setSort] = useState<SortState<K>>(initial);

  const sorted = useMemo(() => {
    const get = getters[sort.key];
    const factor = sort.dir === 'asc' ? 1 : -1;
    return [...rows].sort((a, b) => {
      const va = get(a);
      const vb = get(b);
      if (va === vb) return 0;
      if (va === null || va === undefined || va === '') return 1;
      if (vb === null || vb === undefined || vb === '') return -1;
      const cmp = typeof va === 'number' && typeof vb === 'number' ? va - vb : collator.compare(String(va), String(vb));
      return cmp * factor;
    });
    // getters suele ser un literal: se ordena por filas y criterio.
  }, [rows, sort]);

  const toggle = (key: K) =>
    setSort((prev) => ({ key, dir: prev.key === key && prev.dir === 'asc' ? 'desc' : 'asc' }));

  return { sorted, sort, setSort, toggle };
}
