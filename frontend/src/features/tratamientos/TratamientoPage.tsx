import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import {
  api,
  errorMessage,
  isForbidden,
  isNotFound,
  MSG_FORBIDDEN_RESOURCE,
  MSG_NOT_FOUND,
} from '../../api/client';
import type { TratamientoResponse } from '../../api/types';
import { useSession } from '../../auth/useSession';
import { Badge, Button, Card, ConfirmDialog, ErrorState, PageHeader, Skeleton, useToast } from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { tratamientoPaths } from '../../routes';
import { TratamientoDialog } from './TratamientoDialog';

export function TratamientoPage() {
  const { id: rawId } = useParams();
  const id = Number(rawId);
  const validId = Number.isInteger(id) && id > 0;
  const { role, isStaff } = useSession();
  const tPaths = tratamientoPaths(role);
  const back = { to: tPaths.list, label: isStaff ? 'Tratamientos' : 'Mis tratamientos' };
  const dir = useDirectory();
  const toast = useToast();
  const navigate = useNavigate();

  const { data, error, initialLoading, loading, reload, setData } = useAsync(
    (signal) => api.get<TratamientoResponse>(`/tratamiento/${id}`, { signal }),
    [id],
    { enabled: validId },
  );

  const [editando, setEditando] = useState(false);
  const [borrando, setBorrando] = useState(false);
  const [busy, setBusy] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const eliminar = async () => {
    if (!data) return;
    setBusy(true);
    setDeleteError(null);
    try {
      await api.delete(`/tratamiento/${data.id}`);
      toast.success('Tratamiento eliminado');
      setBorrando(false);
      navigate(tPaths.list);
    } catch (err) {
      setDeleteError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (!validId || (error && (isNotFound(error) || isForbidden(error)))) {
    // Un paciente recibe 403 tanto si no existe como si no es suyo.
    const message = validId && isForbidden(error) ? MSG_FORBIDDEN_RESOURCE : MSG_NOT_FOUND;
    return (
      <>
        <PageHeader title="Tratamiento" back={back} />
        <Card>
          <ErrorState message={message} />
          <p>
            <Link to={back.to}>Volver a {back.label.toLowerCase()}</Link>
          </p>
        </Card>
      </>
    );
  }

  return (
    <>
      <PageHeader
        context={isStaff ? 'Área profesional' : 'Área de paciente'}
        title={data?.nombre ?? 'Tratamiento'}
        back={back}
        actions={
          isStaff && data ? (
            <>
              <Button onClick={() => setEditando(true)}>Editar</Button>
              <Button variant="danger" onClick={() => setBorrando(true)}>
                Eliminar
              </Button>
            </>
          ) : undefined
        }
      />
      <Card busy={loading}>
        {initialLoading ? (
          <Skeleton rows={4} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : data ? (
          <dl className="grid">
            <div className="stack tight">
              <dt className="muted">Tratamiento</dt>
              <dd>{data.nombre}</dd>
            </div>
            {isStaff && (
              <div className="stack tight">
                <dt className="muted">Paciente</dt>
                <dd>{dir.pacienteNombre(data.pacienteId)}</dd>
              </div>
            )}
            <div className="stack tight">
              <dt className="muted">Profesional</dt>
              <dd>{dir.profesionalNombre(data.profesionalId)}</dd>
            </div>
            <div className="stack tight">
              <dt className="muted">Estado</dt>
              <dd>
                <Badge value={data.estado} />
              </dd>
            </div>
          </dl>
        ) : null}
      </Card>
      {isStaff && data && (
        <>
          <TratamientoDialog
            open={editando}
            tratamiento={data}
            onClose={() => setEditando(false)}
            onSaved={(saved) => {
              setEditando(false);
              setData(saved);
            }}
          />
          <ConfirmDialog
            open={borrando}
            title={`¿Eliminar el tratamiento «${data.nombre}»?`}
            description={<p>Paciente: {dir.pacienteNombre(data.pacienteId)}.</p>}
            confirmLabel="Eliminar tratamiento"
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
      )}
    </>
  );
}
