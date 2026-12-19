import { useEffect, useMemo, useState } from 'react';

export const PAGE_SIZE = 10;

export function usePagination<T>(items: readonly T[], resetKey: unknown = undefined, pageSize = PAGE_SIZE) {
  const [page, setPage] = useState(1);
  const pages = Math.max(1, Math.ceil(items.length / pageSize));

  useEffect(() => setPage(1), [resetKey]);
  useEffect(() => {
    if (page > pages) setPage(pages);
  }, [page, pages]);

  const current = Math.min(page, pages);
  const pageItems = useMemo(
    () => items.slice((current - 1) * pageSize, current * pageSize),
    [items, current, pageSize],
  );

  return { page: current, setPage, pageItems, total: items.length, pageSize, pages };
}
