import type { Key, ReactNode } from 'react';
import type { SortState } from '../hooks/useSort';
import { cx } from './cx';

export interface Column<T> {
  key: string;
  label: string;
  render?: (row: T) => ReactNode;
  align?: 'left' | 'right';
  sortable?: boolean;
  isAction?: boolean;
}

export interface DataTableProps<T> {
  caption: string;
  columns: readonly Column<T>[];
  rows: readonly T[];
  rowKey: (row: T) => Key;
  sort?: SortState;
  onSort?: (key: string) => void;
  busy?: boolean;
  className?: string;
}

export function DataTable<T>({ caption, columns, rows, rowKey, sort, onSort, busy, className }: DataTableProps<T>) {
  return (
    <table className={cx('table', className)} aria-busy={busy || undefined}>
      <caption className="sr-only">{caption}</caption>
      <thead>
        <tr>
          {columns.map((col) => {
            const active = sort?.key === col.key;
            const ariaSort = col.sortable && onSort ? (active ? (sort.dir === 'asc' ? 'ascending' : 'descending') : 'none') : undefined;
            return (
              <th key={col.key} scope="col" className={col.align === 'right' ? 'right' : undefined} aria-sort={ariaSort}>
                {col.sortable && onSort ? (
                  <button type="button" className="sort-button" onClick={() => onSort(col.key)}>
                    {col.label}
                    <span aria-hidden="true">{active ? (sort.dir === 'asc' ? ' ↑' : ' ↓') : ' ↕'}</span>
                  </button>
                ) : (
                  col.label
                )}
              </th>
            );
          })}
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => (
          <tr key={rowKey(row)}>
            {columns.map((col) => (
              <td
                key={col.key}
                data-label={col.isAction ? '' : col.label}
                className={col.align === 'right' ? 'right' : undefined}
              >
                {col.render ? col.render(row) : String((row as Record<string, unknown>)[col.key] ?? '—')}
              </td>
            ))}
          </tr>
        ))}
      </tbody>
    </table>
  );
}
