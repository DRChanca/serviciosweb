import { useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router';
import { api } from '../../api/client';
import type { CitaResponse } from '../../api/types';
import { useSession } from '../../auth/useSession';
import {
  Button,
  Card,
  DataTable,
  DateInput,
  EmptyState,
  ErrorState,
  FormField,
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
import { dayRangeQuery, formatDateTime, validateDayRange } from '../../lib/dates';
import { MSG_SELECT } from '../../lib/validation';
import { useCitaAcciones } from './useCitaAcciones';

type Modo = 'todas' | 'profesional' | 'paciente';

interface Filtro {
  modo: Modo;
  profesionalId: string;
  pacienteId: string;
  desde: string;
  hasta: string;
}

const MODOS = [
  { value: 'todas', label: 'Todas las citas' },
  { value: 'profesional', label: 'Por profesional' },
  { value: 'paciente', label: 'Por paciente' },
];

function cargar(f: Filtro, signal: AbortSignal): Promise<CitaResponse[]> {
  if (f.modo === 'profesional') {
    return api.get<CitaResponse[]>(`/cita/profesional/${f.profesionalId}`, {
      query: dayRangeQuery(f.desde, f.hasta),
      signal,
    });
  }
  if (f.modo === 'paciente') return api.get<CitaResponse[]>(`/cita/paciente/${f.pacienteId}`, { signal });
  return api.get<CitaResponse[]>('/cita', { signal });
}

export function AgendaPage() {
  const dir = useDirectory();
  const { profesionalId: miProfesionalId } = useSession();
  const [params] = useSearchParams();

  // /agenda?profesionalId=3 (enlace desde la ficha del profesional) abre su agenda.
  const inicial = (): Filtro => {
    const id = Number(params.get('profesionalId'));
    const desdeUrl = Number.isInteger(id) && id > 0;
    return {
      modo: desdeUrl ? 'profesional' : 'todas',
      profesionalId: desdeUrl ? String(id) : miProfesionalId ? String(miProfesionalId) : '',
      pacienteId: '',
      desde: '',
      hasta: '',
    };
  };
  const [borrador, setBorrador] = useState<Filtro>(inicial);
  const [aplicado, setAplicado] = useState<Filtro>(borrador);
  const [errores, setErrores] = useState<{ profesionalId?: string; pacienteId?: string; rango?: string }>({});

  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => cargar(aplicado, signal),
    [aplicado],
  );
  const acciones = useCitaAcciones({ staff: true, reload });
  // GET /cita no viene ordenado para el personal: se ordena por fecha en el cliente.
  const { sorted, sort, toggle } = useSort(data ?? [], { fecha: (c) => c.fecha }, { key: 'fecha', dir: 'asc' });
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, aplicado);

  const cambiar = (patch: Partial<Filtro>) => {
    setBorrador((f) => ({ ...f, ...patch }));
    setErrores({});
  };

  const aplicar = (e: FormEvent) => {
    e.preventDefault();
    const nuevos = {
      profesionalId: borrador.modo === 'profesional' && !borrador.profesionalId ? MSG_SELECT : undefined,
      pacienteId: borrador.modo === 'paciente' && !borrador.pacienteId ? MSG_SELECT : undefined,
      rango: borrador.modo === 'profesional' ? (validateDayRange(borrador.desde, borrador.hasta) ?? undefined) : undefined,
    };
    setErrores(nuevos);
    if (nuevos.profesionalId || nuevos.pacienteId || nuevos.rango) return;
    setAplicado({ ...borrador });
  };

  const limpiar = () => {
    const todas: Filtro = { ...borrador, modo: 'todas', desde: '', hasta: '' };
    setBorrador(todas);
    setAplicado(todas);
    setErrores({});
  };

  const titulo =
    aplicado.modo === 'profesional'
      ? `Citas de ${dir.profesionalNombre(Number(aplicado.profesionalId))}`
      : aplicado.modo === 'paciente'
        ? `Citas de ${dir.pacienteNombre(Number(aplicado.pacienteId))}`
        : 'Todas las citas';

  const columns: Column<CitaResponse>[] = [
    { key: 'fecha', label: 'Fecha y hora', sortable: true, render: (c) => formatDateTime(c.fecha) },
    { key: 'paciente', label: 'Paciente', render: (c) => dir.pacienteNombre(c.pacienteId) },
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

  const profesionalOptions = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));
  const pacienteOptions = (dir.pacientes ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));

  return (
    <>
      <PageHeader context="Área profesional" title="Agenda" />
      <Card>
        <form className="toolbar" onSubmit={aplicar} noValidate>
          <FormField label="Ver">
            <Select value={borrador.modo} options={MODOS} onChange={(v) => cambiar({ modo: v as Modo })} />
          </FormField>
          {borrador.modo === 'profesional' && (
            <>
              <FormField label="Profesional" error={errores.profesionalId}>
                <Select
                  value={borrador.profesionalId}
                  options={profesionalOptions}
                  placeholder="Selecciona un profesional"
                  onChange={(v) => cambiar({ profesionalId: v })}
                />
              </FormField>
              <FormField label="Desde" optional error={errores.rango}>
                <DateInput value={borrador.desde} onChange={(v) => cambiar({ desde: v })} />
              </FormField>
              <FormField label="Hasta" optional>
                <DateInput value={borrador.hasta} onChange={(v) => cambiar({ hasta: v })} />
              </FormField>
            </>
          )}
          {borrador.modo === 'paciente' && (
            <FormField label="Paciente" error={errores.pacienteId}>
              <Select
                value={borrador.pacienteId}
                options={pacienteOptions}
                placeholder="Selecciona un paciente"
                onChange={(v) => cambiar({ pacienteId: v })}
              />
            </FormField>
          )}
          <Button type="submit" variant="primary">
            Aplicar
          </Button>
        </form>
      </Card>
      <Card busy={loading}>
        {initialLoading ? (
          <Skeleton rows={6} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          aplicado.modo === 'todas' ? (
            <EmptyState title="Aún no hay citas" />
          ) : (
            <EmptyState
              title={aplicado.modo === 'profesional' ? 'No hay citas en este periodo' : 'Sin resultados'}
              action={<Button onClick={limpiar}>Limpiar filtros</Button>}
            />
          )
        ) : (
          <>
            <h2 role="status">
              {titulo} · {total === 1 ? '1 cita' : `${total} citas`}
            </h2>
            <DataTable
              caption={titulo}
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
      {acciones.dialogs}
    </>
  );
}
