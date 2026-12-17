import { useEffect, useState } from 'react';
import { api } from '../../api/client';
import { invalidatePacientes } from '../../api/directory';
import type { PacienteRequest, PacienteResponse } from '../../api/types';
import { Button, FormAlert, FormField, Modal, TextInput, useToast } from '../../components';
import { useFormErrors } from '../../hooks/useFormErrors';
import { parseOptionalId, validateOptionalId, validateText } from '../../lib/validation';

type Field = 'nombre' | 'usuarioId';

export interface PacienteDialogProps {
  open: boolean;
  /** Sin paciente: alta. Con paciente (cargado por GET /paciente/{id}): edición. */
  paciente?: PacienteResponse;
  onClose: () => void;
  onSaved: (paciente: PacienteResponse) => void;
}

export function PacienteDialog({ open, paciente, onClose, onSaved }: PacienteDialogProps) {
  const toast = useToast();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [nombre, setNombre] = useState('');
  const [cuenta, setCuenta] = useState('');
  const [confirmarCuenta, setConfirmarCuenta] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    setNombre(paciente?.nombre ?? '');
    setCuenta(paciente?.usuarioId != null ? String(paciente.usuarioId) : '');
    setConfirmarCuenta(false);
    clear();
  }, [open, paciente, clear]);

  const validate = () => ({
    nombre: validateText(nombre, { required: true, max: 150 }),
    usuarioId: validateOptionalId(cuenta),
  });

  const original = paciente?.usuarioId ?? null;
  const cambiaCuenta = !!paciente && original !== null && validateOptionalId(cuenta) === undefined && parseOptionalId(cuenta) !== original;
  const desvincula = cambiaCuenta && parseOptionalId(cuenta) === null;

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    // Quitar o sustituir la cuenta vinculada exige un segundo paso explícito.
    if (cambiaCuenta && !confirmarCuenta) {
      setConfirmarCuenta(true);
      return;
    }
    setBusy(true);
    try {
      // PUT es un reemplazo completo: usuarioId siempre se envía para no desvincular la cuenta.
      const body: PacienteRequest = { nombre: nombre.trim(), usuarioId: parseOptionalId(cuenta) };
      const saved = paciente
        ? await api.put<PacienteResponse>(`/paciente/${paciente.id}`, body)
        : await api.post<PacienteResponse>('/paciente', body);
      invalidatePacientes();
      toast.success(paciente ? 'Cambios guardados' : 'Paciente creado');
      onSaved(saved);
    } catch (error) {
      setConfirmarCuenta(false);
      form.fromApiError(error, {
        messages: {
          404: 'La cuenta indicada no existe',
          409: 'La cuenta indicada ya está vinculada a otro paciente',
        },
      });
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      open={open}
      title={paciente ? 'Editar paciente' : 'Nuevo paciente'}
      onClose={onClose}
      onSubmit={submit}
      busy={busy}
      formRef={form.formRef}
      actions={
        <>
          <Button onClick={onClose} disabled={busy}>
            Volver
          </Button>
          <Button type="submit" variant={confirmarCuenta && desvincula ? 'danger' : 'primary'} loading={busy}>
            {confirmarCuenta ? (desvincula ? 'Desvincular y guardar' : 'Cambiar cuenta y guardar') : 'Guardar'}
          </Button>
        </>
      }
    >
      <FormAlert
        message={form.formError}
        fieldErrors={form.fieldErrors}
        labels={{ nombre: 'Nombre', usuarioId: 'Id de cuenta a vincular' }}
      />
      <FormField label="Nombre" required error={form.errorFor('nombre')} hint="Máximo 150 caracteres.">
        <TextInput
          value={nombre}
          onChange={(v) => {
            setNombre(v);
            form.clearField('nombre');
          }}
          onBlur={() => form.setField('nombre', validate().nombre)}
          maxLength={150}
        />
      </FormField>
      <FormField
        label="Id de cuenta a vincular"
        optional
        error={form.errorFor('usuarioId')}
        hint="Cuenta con rol Paciente que todavía no esté vinculada."
      >
        <TextInput
          type="number"
          min={1}
          step={1}
          inputMode="numeric"
          value={cuenta}
          onChange={(v) => {
            setCuenta(v);
            setConfirmarCuenta(false);
            form.clearField('usuarioId');
          }}
          onBlur={() => form.setField('usuarioId', validate().usuarioId)}
        />
      </FormField>
      {paciente && original !== null && cuenta.trim() !== '' && (
        <Button
          variant="link"
          onClick={() => {
            setCuenta('');
            setConfirmarCuenta(false);
            form.clearField('usuarioId');
          }}
        >
          Desvincular cuenta #{original}
        </Button>
      )}
      {confirmarCuenta && (
        <div className="alert" role="alert">
          <p>
            {desvincula
              ? `Se desvinculará la cuenta #${original}. Su titular dejará de ver sus citas y tratamientos.`
              : `Se sustituirá la cuenta #${original} por la #${cuenta.trim()}. El titular de la cuenta #${original} dejará de ver sus citas y tratamientos.`}
          </p>
        </div>
      )}
    </Modal>
  );
}
