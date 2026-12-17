import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { api } from '../../api/client';
import type { EstadoTratamiento, TratamientoResponse } from '../../api/types';
import { ESTADOS_TRATAMIENTO } from '../../api/types';
import { useSession } from '../../auth/useSession';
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
  Select,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { ESTADO_LABEL } from '../../lib/format';
import { parseOptionalId } from '../../lib/validation';
import { tratamientoPaths } from '../../routes';
import { TratamientoDialog } from './TratamientoDialog';

type SortKey = 'nombre' | 'paciente' | 'profesional' | 'estado';

const ESTADO_OPTIONS = ESTADOS_TRATAMIENTO.map((e) => ({ value: e, label: ESTADO_LABEL[e] }));

function readEstado(value: string | null): EstadoTratamiento | '' {
  return ESTADOS_TRATAMIENTO.includes(value as EstadoTratamiento) ? (value as EstadoTratamiento) : '';
}

export function TratamientosPage() {
  const { role, isStaff, profesionalId: miProfesionalId } = useSession();
  const tPaths = tratamientoPaths(role);
  const dir = useDirectory();
  const [params, setParams] = useSearchParams();
  const [alta, setAlta] = useState(false);

  const estado = readEstado(params.get('estado'));
  // Paciente y profesional son vistas excluyentes: cada una tiene su propio endpoint.
  const pacienteId = isStaff ? parseOptionalId(params.get('pacienteId') ?? '') : null;
  const profesionalId = isStaff && pacienteId === null ? parseOptionalId(params.get('profesionalId') ?? '') : null;
  const filtered = estado !== '' || pacienteId !== null || profesionalId !== null;

  const setFilter = (key: 'estado' | 'pacienteId' | 'profesionalId', value: string) => {
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        if (value) next.set(key, value);
        else next.delete(key);
        if (key === 'pacienteId' && value) next.delete('profesionalId');
        if (key === 'profesionalId' && value) next.delete('pacienteId');
        return next;
      },
      { replace: true },
    );
  };

  const { data, error, initialLoading, loading, reload } = useAsync(
    async (signal) => {
      if (pacienteId !== null) {
        return api.get<TratamientoResponse[]>(`/tratamiento/paciente/${pacienteId}`, { query: { estado }, signal });
      }
      if (profesionalId !== null) {
        // Este endpoint no admite estado: se filtra en cliente.
        const list = await api.get<TratamientoResponse[]>(`/tratamiento/profesional/${profesionalId}`, { signal });
        return estado ? list.filter((t) => t.estado === estado) : list;
      }
      return api.get<TratamientoResponse[]>('/tratamiento', { query: { estado }, signal });
    },
    [estado, pacienteId, profesionalId],
  );

  const { sorted, sort, toggle } = useSort<TratamientoResponse, SortKey>(
    data ?? [],
    {
      nombre: (t) => t.nombre,
      paciente: (t) => dir.pacienteNombre(t.pacienteId),
      profesional: (t) => dir.profesionalNombre(t.profesionalId),
      estado: (t) => ESTADO_LABEL[t.estado],
    },
    { key: 'nombre', dir: 'asc' },
  );
  const { pageItems, page, setPage, total, pageSize } = usePagination(
    sorted,
    `${estado}|${pacienteId}|${profesionalId}`,
  );

  const columns: Column<TratamientoResponse>[] = [
    {
      key: 'nombre',
      label: 'Tratamiento',
      sortable: true,
      render: (t) => <Link to={tPaths.detail(t.id)}>{t.nombre}</Link>,
    },
    ...(isStaff
      ? [
          {
            key: 'paciente',
            label: 'Paciente',
            sortable: true,
            render: (t: TratamientoResponse) => dir.pacienteNombre(t.pacienteId),
          },
        ]
      : []),
    { key: 'profesional', label: 'Profesional', sortable: true, render: (t) => dir.profesionalNombre(t.profesionalId) },
    { key: 'estado', label: 'Estado', sortable: true, render: (t) => <Badge value={t.estado} /> },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (t) => (
        <Link to={tPaths.detail(t.id)} aria-label={`Ver tratamiento ${t.nombre}`}>
          Ver →
        </Link>
      ),
    },
  ];

  const pacienteOptions = (dir.pacientes ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));
  const profesionalOptions = (dir.profesionales ?? []).map((p) => ({
    value: String(p.id),
    label: p.id === miProfesionalId ? `${p.nombre} (yo)` : p.nombre,
  }));

  // Sin ficha profesional el backend responde 404 al alta.
  const puedeCrear = isStaff && miProfesionalId !== null;
  const nuevo = puedeCrear ? (
    <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta(true)}>
      Nuevo tratamiento
    </Button>
  ) : undefined;

  return (
    <>
      <PageHeader
        context={isStaff ? 'Área profesional' : 'Área de paciente'}
        title={isStaff ? 'Tratamientos' : 'Mis tratamientos'}
        actions={nuevo}
      />
      <Card busy={loading}>
        <div className="toolbar">
          <FormField label="Estado">
            <Select value={estado} options={ESTADO_OPTIONS} placeholder="Todos" onChange={(v) => setFilter('estado', v)} />
          </FormField>
          {isStaff && (
            <>
              <FormField label="Paciente">
                <Select
                  value={pacienteId !== null ? String(pacienteId) : ''}
                  options={pacienteOptions}
                  placeholder="Todos"
                  onChange={(v) => setFilter('pacienteId', v)}
                />
              </FormField>
              <FormField label="Profesional">
                <Select
                  value={profesionalId !== null ? String(profesionalId) : ''}
                  options={profesionalOptions}
                  placeholder="Todos"
                  onChange={(v) => setFilter('profesionalId', v)}
                />
              </FormField>
            </>
          )}
        </div>
        {initialLoading ? (
          <Skeleton rows={6} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          filtered ? (
            <EmptyState
              title="Sin resultados"
              action={<Button onClick={() => setParams({}, { replace: true })}>Limpiar filtros</Button>}
            />
          ) : (
            <EmptyState
              title={isStaff ? 'Aún no hay tratamientos' : 'Aún no tienes tratamientos'}
              action={puedeCrear ? <Button onClick={() => setAlta(true)}>Nuevo tratamiento</Button> : undefined}
            />
          )
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 tratamiento' : `${total} tratamientos`}</h2>
            <DataTable
              caption={isStaff ? 'Tratamientos' : 'Mis tratamientos'}
              columns={columns}
              rows={pageItems}
              rowKey={(t) => t.id}
              sort={sort}
              onSort={(key) => toggle(key as SortKey)}
              busy={loading}
            />
            <Pagination page={page} total={total} pageSize={pageSize} onChange={setPage} />
          </>
        )}
      </Card>
      {puedeCrear && (
        <TratamientoDialog
          open={alta}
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
