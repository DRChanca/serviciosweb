import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { api, errorMessage, isConflict, isNotFound, MSG_NOT_FOUND } from '../../api/client';
import { getProfesional, invalidateProfesionales } from '../../api/directory';
import { useSession } from '../../auth/useSession';
import { Badge, Button, Card, ConfirmDialog, EmptyState, ErrorState, PageHeader, Skeleton, useToast } from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { TIPO_LABEL } from '../../lib/format';
import { paths } from '../../routes';
import { ProfesionalDialog } from './ProfesionalDialog';

const BACK = { to: paths.profesionales, label: 'Profesionales' };

export function ProfesionalPage() {
  const { id: idParam } = useParams();
  const id = Number(idParam);
  const valido = Number.isInteger(id) && id > 0;
  const { isStaff } = useSession();
  const navigate = useNavigate();
  const toast = useToast();

  const { data, error, initialLoading, loading, reload, setData } = useAsync(
    (signal) => getProfesional(id, signal),
    [id],
    { enabled: valido },
  );

  const [editando, setEditando] = useState(false);
  const [borrando, setBorrando] = useState(false);
  const [busy, setBusy] = useState(false);
  const [borrarError, setBorrarError] = useState<string | null>(null);

  if (!valido || isNotFound(error)) {
    return (
      <>
        <PageHeader title="Ficha de profesional" back={BACK} />
        <Card>
          <EmptyState title={MSG_NOT_FOUND} action={<Link to={paths.profesionales}>Volver a profesionales</Link>} />
        </Card>
      </>
    );
  }

  if (!data) {
    return (
      <>
        <PageHeader title="Ficha de profesional" back={BACK} />
        <Card>{initialLoading || !error ? <Skeleton rows={4} /> : <ErrorState error={error} onRetry={reload} />}</Card>
      </>
    );
  }

  const eliminar = async () => {
    setBusy(true);
    setBorrarError(null);
    try {
      await api.delete(`/profesional/${data.id}`);
      invalidateProfesionales();
      toast.success('Profesional eliminado');
      setBorrando(false);
      navigate(paths.profesionales);
    } catch (err) {
      setBorrarError(
        isConflict(err)
          ? 'No se puede eliminar: el profesional tiene citas, tratamientos o nóminas asociados. Elimínalos primero'
          : errorMessage(err),
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <PageHeader
        context={`Ficha de profesional · #${data.id}`}
        title={data.nombre}
        back={BACK}
        actions={
          isStaff && (
            <>
              <Button variant="ghost" onClick={() => setEditando(true)}>
                Editar
              </Button>
              <Button variant="danger" onClick={() => setBorrando(true)}>
                Eliminar
              </Button>
            </>
          )
        }
      />
      <Card title="Datos" busy={loading}>
        {error ? <ErrorState error={error} onRetry={reload} /> : null}
        <dl className="grid">
          <div className="stack tight">
            <dt className="muted">Tipo</dt>
            <dd>
              <Badge value={data.tipo} />
            </dd>
          </div>
          {data.tipo === 'MEDICO' && (
            <div className="stack tight">
              <dt className="muted">Nº de registro</dt>
              <dd>{data.numeroRegistro ?? '—'}</dd>
            </div>
          )}
          {isStaff && (
            <>
              <div className="stack tight">
                <dt className="muted">Cupo de coches</dt>
                <dd>{data.maxCoches}</dd>
              </div>
              <div className="stack tight">
                <dt className="muted">Cuenta</dt>
                <dd>
                  {data.usuarioId !== null ? (
                    <Badge value={`Vinculada · #${data.usuarioId}`} tone="active" />
                  ) : (
                    <Badge value="Sin cuenta" />
                  )}
                </dd>
              </div>
            </>
          )}
        </dl>
      </Card>
      {isStaff && (
        <>
          <ProfesionalDialog
            open={editando}
            tipo={data.tipo}
            profesional={data}
            onClose={() => setEditando(false)}
            onSaved={(p) => {
              setEditando(false);
              setData(p);
            }}
          />
          <ConfirmDialog
            open={borrando}
            title={`¿Eliminar a ${data.nombre} (${TIPO_LABEL[data.tipo]})?`}
            description={
              <p>
                Sus matrículas seguirán en el parking. Dale de baja los coches antes de eliminar la ficha (debe hacerlo
                su titular desde «Mis coches»).
              </p>
            }
            confirmLabel="Eliminar profesional"
            busy={busy}
            busyLabel="Eliminando…"
            error={borrarError}
            onConfirm={eliminar}
            onClose={() => {
              setBorrando(false);
              setBorrarError(null);
            }}
          />
        </>
      )}
    </>
  );
}
