import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import type { NominaResponse } from '../../api/types';
import { useSession } from '../../auth/useSession';
import {
  Button,
  Card,
  DataTable,
  EmptyState,
  ErrorState,
  FormField,
  Icon,
  PageHeader,
  Pagination,
  Select,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { formatEuros } from '../../lib/format';
import { nominaPaths } from '../../routes';
import { listNominas, listNominasDe } from './api';
import { NominaDialog } from './NominaDialog';

type SortKey = 'id' | 'profesional' | 'importe';

export function NominasPage() {
  const { role } = useSession();
  const esMedico = role === 'MEDICO';
  const rutas = nominaPaths(role);
  const dir = useDirectory();
  const [params, setParams] = useSearchParams();
  const filtroRaw = esMedico ? (params.get('profesionalId') ?? '') : '';
  const filtro = /^\d+$/.test(filtroRaw) ? Number(filtroRaw) : null;
  const [alta, setAlta] = useState(false);

  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => (filtro !== null ? listNominasDe(filtro, signal) : listNominas(signal)),
    [filtro],
  );
  const { sorted, sort, toggle } = useSort<NominaResponse, SortKey>(
    data ?? [],
    { id: (n) => n.id, profesional: (n) => dir.profesionalNombre(n.profesionalId), importe: (n) => n.dineroAlMes },
    { key: 'id', dir: 'asc' },
  );
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, String(filtro));

  const setFiltro = (v: string) => setParams(v ? { profesionalId: v } : {}, { replace: true });

  const columns: Column<NominaResponse>[] = [
    { key: 'id', label: 'Nómina', sortable: true, render: (n) => <Link to={rutas.detail(n.id)}>#{n.id}</Link> },
    ...(esMedico
      ? [{ key: 'profesional', label: 'Profesional', sortable: true, render: (n: NominaResponse) => dir.profesionalNombre(n.profesionalId) }]
      : []),
    { key: 'importe', label: 'Importe mensual', align: 'right', sortable: true, render: (n) => formatEuros(n.dineroAlMes) },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (n) => (
        <Link to={rutas.detail(n.id)} aria-label={`Ver nómina #${n.id}`}>
          Ver nómina →
        </Link>
      ),
    },
  ];

  const opciones = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));

  return (
    <>
      <PageHeader
        context="Área profesional"
        title={esMedico ? 'Nóminas' : 'Mis nóminas'}
        actions={
          esMedico && (
            <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta(true)}>
              Nueva nómina
            </Button>
          )
        }
      />
      <Card busy={loading}>
        {esMedico && (
          <div className="toolbar">
            <FormField label="Profesional">
              <Select value={filtroRaw} options={opciones} placeholder="Todos" onChange={setFiltro} />
            </FormField>
          </div>
        )}
        {initialLoading ? (
          <Skeleton rows={5} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          !esMedico ? (
            <EmptyState title="Aún no tienes nóminas" />
          ) : filtro !== null ? (
            <EmptyState title="Sin resultados" action={<Button onClick={() => setFiltro('')}>Limpiar filtros</Button>} />
          ) : (
            <EmptyState title="Aún no hay nóminas" action={<Button onClick={() => setAlta(true)}>Nueva nómina</Button>} />
          )
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 nómina' : `${total} nóminas`}</h2>
            <DataTable
              caption={esMedico ? 'Nóminas' : 'Mis nóminas'}
              columns={columns}
              rows={pageItems}
              rowKey={(n) => n.id}
              sort={sort}
              onSort={(key) => toggle(key as SortKey)}
              busy={loading}
            />
            <Pagination page={page} total={total} pageSize={pageSize} onChange={setPage} />
          </>
        )}
      </Card>
      {esMedico && (
        <NominaDialog
          open={alta}
          profesionalId={filtro}
          onClose={() => setAlta(false)}
          onSaved={() => {
            setAlta(false);
            reload();
          }}
        />
      )}
    </>
  );
}
