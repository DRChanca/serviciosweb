import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';
import { api } from '../../api/client';
import type { CitaResponse } from '../../api/types';
import {
  Button,
  Card,
  DataTable,
  EmptyState,
  ErrorState,
  Icon,
  PageHeader,
  Pagination,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { formatDateTime } from '../../lib/dates';
import { CitaDialog } from './CitaDialog';
import { useCitaAcciones } from './useCitaAcciones';

export function MisCitasPage() {
  const dir = useDirectory();
  const [params, setParams] = useSearchParams();
  const [pedir, setPedir] = useState<{ profesionalId?: number } | null>(null);

  // /mis-citas?nueva=1&profesionalId=3 abre «Pedir cita»; se limpia la URL para no reabrirlo.
  useEffect(() => {
    if (params.get('nueva') !== '1') return;
    const id = Number(params.get('profesionalId'));
    setPedir({ profesionalId: Number.isInteger(id) && id > 0 ? id : undefined });
    setParams({}, { replace: true });
  }, [params, setParams]);

  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => api.get<CitaResponse[]>('/cita', { signal }),
    [],
  );
  const acciones = useCitaAcciones({ staff: false, reload });
  const { sorted, sort, toggle } = useSort(data ?? [], { fecha: (c) => c.fecha }, { key: 'fecha', dir: 'asc' });
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, '');

  const columns: Column<CitaResponse>[] = [
    { key: 'fecha', label: 'Fecha y hora', sortable: true, render: (c) => formatDateTime(c.fecha) },
    { key: 'profesional', label: 'Profesional', render: (c) => dir.profesionalNombre(c.profesionalId) },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (c) => (
        <div className="actions">
          <Button
            variant="ghost"
            loading={acciones.abriendo === c.id}
            loadingText="Abriendo…"
            onClick={() => acciones.editar(c)}
          >
            Editar
          </Button>
          <Button variant="ghost" className="danger" onClick={() => acciones.cancelar(c)}>
            Cancelar cita
          </Button>
        </div>
      ),
    },
  ];

  const nueva = () => setPedir({});

  return (
    <>
      <PageHeader
        context="Área de paciente"
        title="Mis citas"
        actions={
          <Button variant="primary" icon={<Icon name="plus" />} onClick={nueva}>
            Pedir cita
          </Button>
        }
      />
      <Card busy={loading}>
        {initialLoading ? (
          <Skeleton rows={5} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          <EmptyState title="Aún no tienes citas" action={<Button onClick={nueva}>Pedir cita</Button>} />
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 cita' : `${total} citas`}</h2>
            <DataTable
              caption="Mis citas"
              columns={columns}
              rows={pageItems}
              rowKey={(c) => c.id}
              sort={sort}
              onSort={() => toggle('fecha')}
              busy={loading}
            />
            <Pagination page={page} total={total} pageSize={pageSize} onChange={setPage} />
          </>
        )}
      </Card>
      <CitaDialog
        open={!!pedir}
        profesionalId={pedir?.profesionalId}
        onClose={() => setPedir(null)}
        onSaved={() => {
          setPedir(null);
          reload();
        }}
      />
      {acciones.dialogs}
    </>
  );
}
