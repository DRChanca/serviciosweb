import { useEffect, useState } from 'react';
import { api } from '../../api/client';
import { invalidateProfesionales } from '../../api/directory';
import type {
  CreateEnfermeroRequest,
  CreateMedicoRequest,
  ProfesionalResponse,
  TipoProfesional,
  UpdateProfesionalRequest,
} from '../../api/types';
import { Button, ConfirmDialog, FormAlert, FormField, Modal, TextInput, useToast } from '../../components';
import { useFormErrors } from '../../hooks/useFormErrors';
import { parseOptionalId, validateOptionalId, validateText } from '../../lib/validation';

type Field = 'nombre' | 'numeroRegistro' | 'usuarioId';

const LABELS: Record<Field, string> = {
  nombre: 'Nombre',
  numeroRegistro: 'Nº de registro',
  usuarioId: 'Id de cuenta a vincular',
};

export interface ProfesionalDialogProps {
  open: boolean;
  /** Tipo del alta. En edición se toma del profesional y no se puede cambiar. */
  tipo: TipoProfesional;
  /** Con profesional (cargado por GET /profesional/{id}): edición. */
  profesional?: ProfesionalResponse;
  onClose: () => void;
  onSaved: (profesional: ProfesionalResponse) => void;
}

export function ProfesionalDialog({ open, tipo, profesional, onClose, onSaved }: ProfesionalDialogProps) {
  const toast = useToast();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [nombre, setNombre] = useState('');
  const [numeroRegistro, setNumeroRegistro] = useState('');
  const [usuarioId, setUsuarioId] = useState('');
  const [confirmarCuenta, setConfirmarCuenta] = useState(false);
  const [busy, setBusy] = useState(false);

  const efectivo = profesional?.tipo ?? tipo;
  const esMedico = efectivo === 'MEDICO';

  useEffect(() => {
    if (!open) return;
    setNombre(profesional?.nombre ?? '');
    setNumeroRegistro(profesional?.numeroRegistro ?? '');
    setUsuarioId(profesional?.usuarioId != null ? String(profesional.usuarioId) : '');
    setConfirmarCuenta(false);
    clear();
  }, [open, profesional, clear]);

  const validate = () => ({
    nombre: validateText(nombre, { required: true, max: 150 }),
    numeroRegistro: esMedico ? validateText(numeroRegistro, { required: true, max: 100 }) : undefined,
    usuarioId: validateOptionalId(usuarioId),
  });

  const guardar = async () => {
    setBusy(true);
    try {
      const cuenta = parseOptionalId(usuarioId);
      let saved: ProfesionalResponse;
      if (profesional) {
        // PUT completo: usuarioId siempre se reenvía (null desvincula); un enfermero no lleva nº de registro.
        const body: UpdateProfesionalRequest = {
          nombre: nombre.trim(),
          numeroRegistro: esMedico ? numeroRegistro.trim() : null,
          usuarioId: cuenta,
        };
        saved = await api.put<ProfesionalResponse>(`/profesional/${profesional.id}`, body);
      } else if (esMedico) {
        const body: CreateMedicoRequest = { nombre: nombre.trim(), numeroRegistro: numeroRegistro.trim(), usuarioId: cuenta };
        saved = await api.post<ProfesionalResponse>('/profesional/medico', body);
      } else {
        const body: CreateEnfermeroRequest = { nombre: nombre.trim(), usuarioId: cuenta };
        saved = await api.post<ProfesionalResponse>('/profesional/enfermero', body);
      }
      invalidateProfesionales();
      toast.success(profesional ? 'Cambios guardados' : 'Profesional creado');
      onSaved(saved);
    } catch (error) {
      form.fromApiError(error);
    } finally {
      setBusy(false);
      setConfirmarCuenta(false);
    }
  };

  const submit = () => {
    if (busy || !form.setLocal(validate())) return;
    const anterior = profesional?.usuarioId ?? null;
    if (profesional && anterior !== null && parseOptionalId(usuarioId) !== anterior) {
      setConfirmarCuenta(true);
      return;
    }
    void guardar();
  };

  const nuevaCuenta = parseOptionalId(usuarioId);

  return (
    <>
      <Modal
        open={open}
        title={profesional ? 'Editar profesional' : esMedico ? 'Nuevo médico' : 'Nuevo enfermero'}
        onClose={onClose}
        onSubmit={submit}
        busy={busy}
        formRef={form.formRef}
        actions={
          <>
            <Button onClick={onClose} disabled={busy}>
              Volver
            </Button>
            <Button type="submit" variant="primary" loading={busy}>
              Guardar
            </Button>
          </>
        }
      >
        <FormAlert message={form.formError} fieldErrors={form.fieldErrors} labels={LABELS} />
        <FormField label={LABELS.nombre} required error={form.errorFor('nombre')} hint="Máximo 150 caracteres.">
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
        {esMedico && (
          <FormField
            label={LABELS.numeroRegistro}
            required
            error={form.errorFor('numeroRegistro')}
            hint="Único. Máximo 100 caracteres."
          >
            <TextInput
              value={numeroRegistro}
              onChange={(v) => {
                setNumeroRegistro(v);
                form.clearField('numeroRegistro');
              }}
              onBlur={() => form.setField('numeroRegistro', validate().numeroRegistro)}
              maxLength={100}
            />
          </FormField>
        )}
        <FormField
          label={LABELS.usuarioId}
          optional
          error={form.errorFor('usuarioId')}
          hint={`La cuenta debe tener rol ${esMedico ? 'Médico' : 'Enfermero'}. Déjalo vacío para no vincular ninguna.`}
        >
          <TextInput
            type="number"
            step={1}
            min={1}
            inputMode="numeric"
            value={usuarioId}
            onChange={(v) => {
              setUsuarioId(v);
              form.clearField('usuarioId');
            }}
            onBlur={() => form.setField('usuarioId', validate().usuarioId)}
          />
        </FormField>
      </Modal>
      <ConfirmDialog
        open={confirmarCuenta}
        tone="primary"
        title={nuevaCuenta === null ? '¿Desvincular la cuenta?' : '¿Cambiar la cuenta vinculada?'}
        description={
          <p>
            La cuenta #{profesional?.usuarioId} dejará de estar vinculada a {profesional?.nombre} y perderá «Mis coches» y
            «Mis nóminas».
          </p>
        }
        confirmLabel={nuevaCuenta === null ? 'Desvincular y guardar' : 'Cambiar y guardar'}
        busy={busy}
        busyLabel="Guardando…"
        onConfirm={() => void guardar()}
        onClose={() => setConfirmarCuenta(false)}
      />
    </>
  );
}
