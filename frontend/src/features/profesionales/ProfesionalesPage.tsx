import { useState } from 'react';
import { Link } from 'react-router';
import { api } from '../../api/client';
import { getProfesionales, searchProfesionales } from '../../api/directory';
import type { ProfesionalResponse, TipoProfesional } from '../../api/types';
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
  SearchInput,
  Select,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDebouncedValue } from '../../hooks/useDebouncedValue';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { paths } from '../../routes';
import { ProfesionalDialog } from './ProfesionalDialog';

type Filtro = '' | TipoProfesional;

const TIPO_OPCIONES = [
  { value: '', label: 'Todos' },
  { value: 'MEDICO', label: 'Médicos' },
  { value: 'ENFERMERO', label: 'Enfermeros' },
];

function cargar(nombre: string, tipo: Filtro, signal: AbortSignal): Promise<ProfesionalResponse[]> {
  // /buscar no filtra por tipo: con texto se combina con filtro local.
  if (nombre) return searchProfesionales(nombre, tipo || undefined, signal);
  if (tipo === 'MEDICO') return api.get<ProfesionalResponse[]>('/profesional/medico', { signal });
  if (tipo === 'ENFERMERO') return api.get<ProfesionalResponse[]>('/profesional/enfermero', { signal });
  return getProfesionales();
}

export function ProfesionalesPage() {
  const { isStaff } = useSession();
  const [texto, setTexto] = useState('');
  const [tipo, setTipo] = useState<Filtro>('');
  const query = useDebouncedValue(texto.trim(), 300);
  const [altaAbierta, setAltaAbierta] = useState(false);
  const [tipoAlta, setTipoAlta] = useState<TipoProfesional>('MEDICO');
  const setAlta = (t: TipoProfesional) => {
    setTipoAlta(t);
    setAltaAbierta(true);
  };

  const { data, error, initialLoading, loading, reload } = useAsync((signal) => cargar(query, tipo, signal), [query, tipo]);
  const { sorted, sort, toggle } = useSort(data ?? [], { nombre: (p) => p.nombre }, { key: 'nombre', dir: 'asc' });
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, `${query}|${tipo}`);

  const filtrado = query !== '' || tipo !== '';
  const limpiar = () => {
    setTexto('');
    setTipo('');
  };

  const columns: Column<ProfesionalResponse>[] = [
    {
      key: 'nombre',
      label: 'Nombre',
      sortable: true,
      render: (p) => <Link to={paths.profesional(p.id)}>{p.nombre}</Link>,
    },
    { key: 'tipo', label: 'Tipo', render: (p) => <Badge value={p.tipo} /> },
    { key: 'registro', label: 'Registro', render: (p) => p.numeroRegistro ?? '—' },
    ...(isStaff
      ? ([
          { key: 'cupo', label: 'Cupo', align: 'right', render: (p) => p.maxCoches },
          {
            key: 'cuenta',
            label: 'Cuenta',
            render: (p) =>
              p.usuarioId !== null ? <Badge value="Vinculada" tone="active" /> : <Badge value="Sin cuenta" />,
          },
        ] satisfies Column<ProfesionalResponse>[])
      : []),
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (p) => (
        <Link to={paths.profesional(p.id)} aria-label={`Ver ficha de ${p.nombre}`}>
          Ver ficha →
        </Link>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        context={isStaff ? 'Área profesional' : undefined}
        title="Profesionales"
        actions={
          isStaff && (
            <>
              <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta('MEDICO')}>
                Nuevo médico
              </Button>
              <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta('ENFERMERO')}>
                Nuevo enfermero
              </Button>
            </>
          )
        }
      />
      <Card busy={loading}>
        <div className="toolbar">
          <FormField label="Buscar por nombre">
            <SearchInput value={texto} onChange={setTexto} />
          </FormField>
          <FormField label="Tipo">
            <Select value={tipo} options={TIPO_OPCIONES} onChange={(v) => setTipo(v as Filtro)} />
          </FormField>
        </div>
        {initialLoading ? (
          <Skeleton rows={6} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          filtrado ? (
            <EmptyState title="Sin resultados" action={<Button onClick={limpiar}>Limpiar filtros</Button>} />
          ) : (
            <EmptyState
              title="Aún no hay profesionales"
              action={isStaff ? <Button onClick={() => setAlta('MEDICO')}>Nuevo médico</Button> : undefined}
            />
          )
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 profesional' : `${total} profesionales`}</h2>
            <DataTable
              caption="Profesionales"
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
      {isStaff && (
        <ProfesionalDialog
          open={altaAbierta}
          tipo={tipoAlta}
          onClose={() => setAltaAbierta(false)}
          onSaved={() => {
            setAltaAbierta(false);
            reload();
          }}
        />
      )}
    </>
  );
}
