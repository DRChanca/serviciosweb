import { useState } from 'react';
import { Link } from 'react-router';
import { searchPacientes } from '../../api/directory';
import type { PacienteResponse } from '../../api/types';
import {
  Badge,
  Button,
  Card,
  DataTable,
  EmptyState,
  ErrorState,
  FormField,
  Icon,
  PageHeader,
  Pagination,
  SearchInput,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDebouncedValue } from '../../hooks/useDebouncedValue';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { paths } from '../../routes';
import { PacienteDialog } from './PacienteDialog';

export function PacientesPage() {
  const [texto, setTexto] = useState('');
  const query = useDebouncedValue(texto.trim(), 300);
  const [alta, setAlta] = useState(false);

  // searchPacientes usa GET /paciente/buscar con texto y GET /paciente (caché) sin él.
  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => searchPacientes(query, signal),
    [query],
  );
  const { sorted, sort, toggle } = useSort(data ?? [], { nombre: (p) => p.nombre }, { key: 'nombre', dir: 'asc' });
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, query);

  const columns: Column<PacienteResponse>[] = [
    { key: 'id', label: 'Ficha', render: (p) => `#${p.id}` },
    { key: 'nombre', label: 'Nombre', sortable: true, render: (p) => <Link to={paths.paciente(p.id)}>{p.nombre}</Link> },
    {
      key: 'cuenta',
      label: 'Cuenta',
      render: (p) => (p.usuarioId !== null ? <Badge value="Vinculada" tone="active" /> : <Badge value="Sin cuenta" />),
    },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (p) => (
        <Link to={paths.paciente(p.id)} aria-label={`Ver ficha de ${p.nombre}`}>
          Ver ficha →
        </Link>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        context="Área profesional"
        title="Pacientes"
        actions={
          <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta(true)}>
            Nuevo paciente
          </Button>
        }
      />
      <Card busy={loading}>
        <div className="toolbar">
          <FormField label="Buscar por nombre">
            <SearchInput value={texto} onChange={setTexto} />
          </FormField>
        </div>
        {initialLoading ? (
          <Skeleton rows={6} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          query ? (
            <EmptyState title="Sin resultados" action={<Button onClick={() => setTexto('')}>Limpiar filtros</Button>} />
          ) : (
            <EmptyState title="Aún no hay pacientes" action={<Button onClick={() => setAlta(true)}>Nuevo paciente</Button>} />
          )
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 paciente' : `${total} pacientes`}</h2>
            <DataTable
              caption="Pacientes"
              columns={columns}
              rows={pageItems}
              rowKey={(p) => p.id}
              sort={sort}
              onSort={(key) => toggle(key as 'nombre')}
              busy={loading}
            />
            <Pagination page={page} total={total} pageSize={pageSize} onChange={setPage} />
          </>
        )}
      </Card>
      <PacienteDialog
        open={alta}
        onClose={() => setAlta(false)}
        onSaved={() => {
          setAlta(false);
          reload();
        }}
      />
    </>
  );
}
