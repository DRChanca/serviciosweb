import { useState } from 'react';
import { errorMessage, isNotFound } from '../../api/client';
import type { EstanciaParkingResponse, MatriculaParkingResponse } from '../../api/types';
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  DataTable,
  EmptyState,
  ErrorState,
  Icon,
  PageHeader,
  Pagination,
  Skeleton,
  useToast,
  type Column,
} from '../../components';
import { useSession } from '../../auth/useSession';
import { useAsync } from '../../hooks/useAsync';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { compareLocalDateTime, formatDateTime, formatDuration, minutesBetween } from '../../lib/dates';
import { CocheDialog } from './CocheDialog';
import { deleteCoche, getCochesDentro, getHistorial, getMisCoches } from './api';

export function MisCochesPage() {
  const { profesional } = useSession();
  const toast = useToast();
  const maxCoches = profesional?.maxCoches ?? 0;

  const coches = useAsync((signal) => getMisCoches(signal), []);
  const dentro = useAsync((signal) => getCochesDentro(signal), []);
  const historial = useAsync((signal) => getHistorial(signal), []);

  const [alta, setAlta] = useState(false);
  const [borrando, setBorrando] = useState<MatriculaParkingResponse | null>(null);
  const [busy, setBusy] = useState(false);
  const [borrarError, setBorrarError] = useState<string | null>(null);

  const reloadAll = () => {
    coches.reload();
    dentro.reload();
    historial.reload();
  };

  const n = coches.data?.length ?? 0;
  const cupoLleno = coches.data !== undefined && n >= maxCoches;

  const eliminar = async () => {
    if (!borrando) return;
    setBusy(true);
    setBorrarError(null);
    try {
      await deleteCoche(borrando.matricula);
      toast.success('Coche dado de baja');
      setBorrando(null);
      reloadAll();
    } catch (err) {
      if (isNotFound(err)) {
        setBorrarError('Esa matrícula ya no está registrada a tu nombre. Se ha actualizado la lista.');
        coches.reload();
      } else {
        setBorrarError(errorMessage(err));
      }
    } finally {
      setBusy(false);
    }
  };

  const dentroOrdenado = [...(dentro.data ?? [])].sort((a, b) => compareLocalDateTime(a.horaLlegada, b.horaLlegada));

  const historialSort = useSort<EstanciaParkingResponse, 'matricula' | 'horaLlegada'>(
    historial.data ?? [],
    { matricula: (e) => e.matricula, horaLlegada: (e) => e.horaLlegada },
    { key: 'horaLlegada', dir: 'desc' },
  );
  const historialPag = usePagination(historialSort.sorted, historial.data);

  const cocheColumns: Column<MatriculaParkingResponse>[] = [
    { key: 'matricula', label: 'Matrícula', render: (c) => <strong>{c.matricula}</strong> },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (c) => (
        <Button variant="danger" onClick={() => setBorrando(c)} aria-label={`Dar de baja ${c.matricula}`}>
          Dar de baja
        </Button>
      ),
    },
  ];

  const dentroColumns: Column<EstanciaParkingResponse>[] = [
    { key: 'matricula', label: 'Matrícula', render: (e) => e.matricula },
    { key: 'horaLlegada', label: 'Llegada', render: (e) => formatDateTime(e.horaLlegada) },
  ];

  const historialColumns: Column<EstanciaParkingResponse>[] = [
    { key: 'matricula', label: 'Matrícula', sortable: true, render: (e) => e.matricula },
    { key: 'horaLlegada', label: 'Llegada', sortable: true, render: (e) => formatDateTime(e.horaLlegada) },
    {
      key: 'horaSalida',
      label: 'Salida',
      render: (e) => (e.horaSalida ? formatDateTime(e.horaSalida) : <Badge value="DENTRO" />),
    },
    {
      key: 'duracion',
      label: 'Duración',
      render: (e) => (e.horaSalida ? formatDuration(minutesBetween(e.horaLlegada, e.horaSalida)) : '—'),
    },
  ];

  const botonAlta = (
    <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta(true)} disabled={cupoLleno}>
      Añadir coche
    </Button>
  );

  return (
    <>
      <PageHeader context="Área profesional" title="Mis coches" actions={botonAlta} />

      <div className="grid">
        <Card
          title="Autorizados"
          actions={coches.data !== undefined && <Badge value={`${n} / ${maxCoches}`} tone="info" />}
          busy={coches.loading}
        >
          {coches.initialLoading ? (
            <Skeleton rows={2} />
          ) : coches.error ? (
            <ErrorState error={coches.error} onRetry={coches.reload} />
          ) : n === 0 ? (
            <EmptyState title="Aún no tienes coches registrados" action={botonAlta} />
          ) : (
            <>
              {cupoLleno && <p className="muted">Has alcanzado el cupo. Da de baja un coche para añadir otro.</p>}
              <DataTable
                caption="Matrículas autorizadas"
                columns={cocheColumns}
                rows={coches.data ?? []}
                rowKey={(c) => c.id}
                busy={coches.loading}
              />
            </>
          )}
        </Card>

        <Card
          title="Dentro ahora"
          actions={
            <Button onClick={dentro.reload} loading={dentro.loading && !dentro.initialLoading} loadingText="Actualizando…">
              Actualizar
            </Button>
          }
          busy={dentro.loading}
        >
          {dentro.initialLoading ? (
            <Skeleton rows={2} />
          ) : dentro.error ? (
            <ErrorState error={dentro.error} onRetry={dentro.reload} />
          ) : dentroOrdenado.length === 0 ? (
            <EmptyState title="Ninguno de tus coches está dentro ahora" />
          ) : (
            <DataTable
              caption="Coches dentro del parking"
              columns={dentroColumns}
              rows={dentroOrdenado}
              rowKey={(e) => e.id}
              busy={dentro.loading}
            />
          )}
        </Card>
      </div>

      <Card title="Historial" busy={historial.loading}>
        {historial.initialLoading ? (
          <Skeleton rows={4} />
        ) : historial.error ? (
          <ErrorState error={historial.error} onRetry={historial.reload} />
        ) : historialPag.total === 0 ? (
          <EmptyState title="Todavía no hay estancias" />
        ) : (
          <>
            <DataTable
              caption="Historial de estancias en el parking"
              columns={historialColumns}
              rows={historialPag.pageItems}
              rowKey={(e) => e.id}
              sort={historialSort.sort}
              onSort={(key) => historialSort.toggle(key as 'matricula' | 'horaLlegada')}
              busy={historial.loading}
            />
            <Pagination
              page={historialPag.page}
              total={historialPag.total}
              pageSize={historialPag.pageSize}
              onChange={historialPag.setPage}
            />
          </>
        )}
      </Card>

      <CocheDialog
        open={alta}
        onClose={() => setAlta(false)}
        onSaved={() => {
          setAlta(false);
          reloadAll();
        }}
        onConflict={coches.reload}
      />

      <ConfirmDialog
        open={!!borrando}
        title={`¿Dar de baja ${borrando?.matricula ?? ''}?`}
        description={
          <p>
            Si das de baja {borrando?.matricula}, dejarás de ver sus estancias en el historial y en Dentro ahora.
          </p>
        }
        confirmLabel="Dar de baja"
        busy={busy}
        busyLabel="Dando de baja…"
        error={borrarError}
        onConfirm={eliminar}
        onClose={() => {
          setBorrando(null);
          setBorrarError(null);
        }}
      />
    </>
  );
}
