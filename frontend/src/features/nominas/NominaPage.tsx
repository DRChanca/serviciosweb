import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { errorMessage, isForbidden, isNotFound, MSG_FORBIDDEN_RESOURCE, MSG_NOT_FOUND } from '../../api/client';
import { useSession } from '../../auth/useSession';
import { Button, Card, ConfirmDialog, EmptyState, ErrorState, PageHeader, Skeleton, useToast } from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { formatEuros } from '../../lib/format';
import { nominaPaths } from '../../routes';
import { deleteNomina, getNomina } from './api';
import { NominaDialog } from './NominaDialog';

export function NominaPage() {
  const { id } = useParams();
  const nominaId = Number(id);
  const valid = Number.isInteger(nominaId) && nominaId > 0;
  const { role } = useSession();
  const esMedico = role === 'MEDICO';
  const rutas = nominaPaths(role);
  const back = { to: rutas.list, label: esMedico ? 'Nóminas' : 'Mis nóminas' };
  const dir = useDirectory();
  const toast = useToast();
  const navigate = useNavigate();

  const { data: nomina, error, initialLoading, loading, reload, setData } = useAsync(
    (signal) => getNomina(nominaId, signal),
    [nominaId],
    { enabled: valid },
  );

  const [editando, setEditando] = useState(false);
  const [borrando, setBorrando] = useState(false);
  const [busy, setBusy] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const eliminar = async () => {
    if (!nomina) return;
    setBusy(true);
    setDeleteError(null);
    try {
      await deleteNomina(nomina.id);
      toast.success('Nómina eliminada');
      setBorrando(false);
      navigate(rutas.list);
    } catch (err) {
      setDeleteError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  // El enfermero recibe 403 tanto si no existe como si no es suya.
  if (!valid || (error && (isNotFound(error) || isForbidden(error)))) {
    return (
      <>
        <PageHeader context="Área profesional" title="Detalle de nómina" back={back} />
        <Card>
          <EmptyState
            title={valid && isForbidden(error) ? MSG_FORBIDDEN_RESOURCE : MSG_NOT_FOUND}
            action={<Link to={rutas.list}>Volver a {back.label.toLowerCase()}</Link>}
          />
        </Card>
      </>
    );
  }

  const profesional = nomina ? dir.profesionalNombre(nomina.profesionalId) : '';

  return (
    <>
      <PageHeader
        context="Área profesional · Nómina"
        title={nomina ? `Nómina #${nomina.id}` : 'Detalle de nómina'}
        back={back}
        actions={
          esMedico &&
          nomina && (
            <>
              <Button onClick={() => setEditando(true)}>Editar</Button>
              <Button variant="danger" onClick={() => setBorrando(true)}>
                Eliminar
              </Button>
            </>
          )
        }
      />
      <Card title="Datos de la nómina" busy={loading}>
        {initialLoading ? (
          <Skeleton rows={3} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : nomina ? (
          <dl className="stack tight">
            <div>
              <dt className="muted">Nómina</dt>
              <dd>#{nomina.id}</dd>
            </div>
            <div>
              <dt className="muted">Profesional</dt>
              <dd>{profesional}</dd>
            </div>
            <div>
              <dt className="muted">Importe mensual</dt>
              <dd>{formatEuros(nomina.dineroAlMes)}</dd>
            </div>
          </dl>
        ) : null}
      </Card>
      {esMedico && nomina && (
        <>
          <NominaDialog
            open={editando}
            nomina={nomina}
            onClose={() => setEditando(false)}
            onSaved={(saved) => {
              setEditando(false);
              setData(saved);
            }}
          />
          <ConfirmDialog
            open={borrando}
            title={`¿Eliminar la nómina #${nomina.id}?`}
            description={
              <p>
                Nómina de {profesional} por {formatEuros(nomina.dineroAlMes)} al mes.
              </p>
            }
            confirmLabel="Eliminar nómina"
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
