import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, errorMessage, isConflict, isNotFound, MSG_NOT_FOUND } from '../../api/client';
import { getPaciente, invalidatePacientes } from '../../api/directory';
import type { PacienteResponse } from '../../api/types';
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  PageHeader,
  Skeleton,
  useToast,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { paths } from '../../routes';
import { PacienteDialog } from './PacienteDialog';

const BACK = { to: paths.pacientes, label: 'Pacientes' };

export function PacientePage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const valid = Number.isSafeInteger(id) && id > 0;
  const navigate = useNavigate();
  const toast = useToast();

  const { data: paciente, error, initialLoading, loading, reload, setData } = useAsync(
    (signal) => getPaciente(id, signal),
    [id],
    { enabled: valid },
  );

  const [editando, setEditando] = useState<PacienteResponse | null>(null);
  const [abriendo, setAbriendo] = useState(false);
  const [borrando, setBorrando] = useState(false);
  const [busy, setBusy] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const editar = async () => {
    setAbriendo(true);
    try {
      // Se relee la ficha para que el PUT reenvíe el usuarioId vigente.
      const fresco = await getPaciente(id);
      setData(fresco);
      setEditando(fresco);
    } catch (err) {
      toast.error(errorMessage(err));
    } finally {
      setAbriendo(false);
    }
  };

  const eliminar = async () => {
    if (!paciente) return;
    setBusy(true);
    setDeleteError(null);
    try {
      await api.delete(`/paciente/${paciente.id}`);
      invalidatePacientes();
      toast.success('Paciente eliminado');
      setBorrando(false);
      navigate(paths.pacientes);
    } catch (err) {
      setDeleteError(
        isConflict(err)
          ? 'No se puede eliminar: el paciente tiene citas o tratamientos asociados. Elimínalos primero'
          : errorMessage(err),
      );
    } finally {
      setBusy(false);
    }
  };

  if (!valid || (error && isNotFound(error))) {
    return (
      <>
        <PageHeader context="Área profesional" title="Ficha de paciente" back={BACK} />
        <Card>
          <EmptyState title={MSG_NOT_FOUND} action={<Link to={paths.pacientes}>Volver a pacientes</Link>} />
        </Card>
      </>
    );
  }

  return (
    <>
      <PageHeader
        context="Área profesional · Paciente"
        title={paciente?.nombre ?? 'Ficha de paciente'}
        back={BACK}
        actions={
          paciente && (
            <>
              <Button onClick={editar} loading={abriendo} loadingText="Cargando…">
                Editar
              </Button>
              <Button variant="danger" onClick={() => setBorrando(true)}>
                Eliminar
              </Button>
            </>
          )
        }
      />
      <Card title="Datos del paciente" busy={loading}>
        {initialLoading ? (
          <Skeleton rows={3} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : paciente ? (
          <dl className="stack tight">
            <div>
              <dt className="muted">Ficha</dt>
              <dd>#{paciente.id}</dd>
            </div>
            <div>
              <dt className="muted">Nombre</dt>
              <dd>{paciente.nombre}</dd>
            </div>
            <div>
              <dt className="muted">Cuenta</dt>
              <dd>
                {paciente.usuarioId !== null ? (
                  <Badge value={`Cuenta vinculada · #${paciente.usuarioId}`} tone="active" />
                ) : (
                  <Badge value="Sin cuenta" />
                )}
              </dd>
            </div>
          </dl>
        ) : null}
      </Card>
      <PacienteDialog
        open={!!editando}
        paciente={editando ?? undefined}
        onClose={() => setEditando(null)}
        onSaved={(saved) => {
          setEditando(null);
          setData(saved);
        }}
      />
      <ConfirmDialog
        open={borrando}
        title={`¿Eliminar a ${paciente?.nombre ?? 'este paciente'}?`}
        description={<p>Se eliminará la ficha del paciente. La cuenta vinculada no se elimina.</p>}
        confirmLabel="Eliminar paciente"
        busy={busy}
        busyLabel="Eliminando…"
        error={deleteError}
        onConfirm={eliminar}
        onClose={() => {
          setBorrando(false);
          setDeleteError(null);
        }}
      />
    </>
  );
}
