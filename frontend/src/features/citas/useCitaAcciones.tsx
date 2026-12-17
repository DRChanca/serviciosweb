import { useState } from 'react';
import { api, errorMessage, isForbidden, MSG_FORBIDDEN_RESOURCE } from '../../api/client';
import type { CitaResponse } from '../../api/types';
import { ConfirmDialog, useToast } from '../../components';
import { useDirectory } from '../../hooks/useDirectory';
import { formatDate, formatTime } from '../../lib/dates';
import { CitaDialog } from './CitaDialog';

/** Editar (GET /cita/{id} + PUT) y cancelar (DELETE) una cita, comunes a Mis citas y Agenda. */
export function useCitaAcciones({ staff, reload }: { staff: boolean; reload: () => void }) {
  const toast = useToast();
  const dir = useDirectory();
  const [editando, setEditando] = useState<CitaResponse | undefined>(undefined);
  const [abriendo, setAbriendo] = useState<number | null>(null);
  const [borrando, setBorrando] = useState<CitaResponse | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const fallo = (err: unknown) => {
    // 403 a un paciente: la cita no es suya o ya no existe.
    if (isForbidden(err)) {
      toast.error(MSG_FORBIDDEN_RESOURCE);
      reload();
      return true;
    }
    return false;
  };

  const editar = async (cita: CitaResponse) => {
    setAbriendo(cita.id);
    try {
      setEditando(await api.get<CitaResponse>(`/cita/${cita.id}`));
    } catch (err) {
      if (!fallo(err)) {
        toast.error(errorMessage(err));
        reload();
      }
    } finally {
      setAbriendo(null);
    }
  };

  const eliminar = async () => {
    if (!borrando) return;
    setBusy(true);
    setError(null);
    try {
      await api.delete(`/cita/${borrando.id}`);
      toast.success('Cita cancelada');
      setBorrando(null);
      reload();
    } catch (err) {
      if (fallo(err)) setBorrando(null);
      else setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const dialogs = (
    <>
      <CitaDialog
        open={!!editando}
        cita={editando}
        staff={staff}
        onClose={() => setEditando(undefined)}
        onSaved={() => {
          setEditando(undefined);
          reload();
        }}
      />
      <ConfirmDialog
        open={!!borrando}
        title={
          borrando
            ? `¿Cancelar la cita del ${formatDate(borrando.fecha)} a las ${formatTime(borrando.fecha)} con ${dir.profesionalNombre(borrando.profesionalId)}?`
            : ''
        }
        irreversible
        confirmLabel="Cancelar cita"
        cancelLabel="Mantener cita"
        busy={busy}
        busyLabel="Cancelando…"
        error={error}
        onConfirm={eliminar}
        onClose={() => {
          setBorrando(null);
          setError(null);
        }}
      />
    </>
  );

  return { editar, cancelar: setBorrando, abriendo, dialogs };
}
