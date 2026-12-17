import { useEffect, useState } from 'react';
import { api } from '../../api/client';
import type {
  CreateTratamientoRequest,
  EstadoTratamiento,
  TratamientoResponse,
  UpdateTratamientoRequest,
} from '../../api/types';
import { ESTADOS_TRATAMIENTO } from '../../api/types';
import { useSession } from '../../auth/useSession';
import { Button, FormAlert, FormField, Modal, Select, TextInput, useToast } from '../../components';
import { useDirectory } from '../../hooks/useDirectory';
import { useFormErrors } from '../../hooks/useFormErrors';
import { ESTADO_LABEL } from '../../lib/format';
import { validateSelect, validateText } from '../../lib/validation';

type Field = 'nombre' | 'pacienteId' | 'profesionalId' | 'estado';

const LABELS: Record<Field, string> = {
  nombre: 'Nombre',
  pacienteId: 'Paciente',
  profesionalId: 'Profesional',
  estado: 'Estado',
};

const ESTADO_OPTIONS = ESTADOS_TRATAMIENTO.map((e) => ({ value: e, label: ESTADO_LABEL[e] }));

export interface TratamientoDialogProps {
  open: boolean;
  /** Sin tratamiento: alta (POST). Con tratamiento: edición (PUT completo). */
  tratamiento?: TratamientoResponse;
  onClose: () => void;
  onSaved: (tratamiento: TratamientoResponse) => void;
}

export function TratamientoDialog({ open, tratamiento, onClose, onSaved }: TratamientoDialogProps) {
  const toast = useToast();
  const { displayName } = useSession();
  const dir = useDirectory();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [nombre, setNombre] = useState('');
  const [pacienteId, setPacienteId] = useState('');
  const [profesionalId, setProfesionalId] = useState('');
  const [estado, setEstado] = useState('');
  const [busy, setBusy] = useState(false);
  const editing = !!tratamiento;

  useEffect(() => {
    if (!open) return;
    setNombre(tratamiento?.nombre ?? '');
    setPacienteId(tratamiento ? String(tratamiento.pacienteId) : '');
    setProfesionalId(tratamiento ? String(tratamiento.profesionalId) : '');
    setEstado(tratamiento?.estado ?? '');
    clear();
  }, [open, tratamiento, clear]);

  const validate = () => ({
    nombre: validateText(nombre, { required: true, max: 150 }),
    pacienteId: validateSelect(pacienteId),
    profesionalId: editing ? validateSelect(profesionalId) : undefined,
    estado: editing ? validateSelect(estado) : undefined,
  });

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    setBusy(true);
    try {
      let saved: TratamientoResponse;
      if (tratamiento) {
        // PUT completo: sin profesionalId el backend reasigna el tratamiento a quien edita.
        const body: UpdateTratamientoRequest = {
          nombre: nombre.trim(),
          pacienteId: Number(pacienteId),
          profesionalId: Number(profesionalId),
          estado: estado as EstadoTratamiento,
        };
        saved = await api.put<TratamientoResponse>(`/tratamiento/${tratamiento.id}`, body);
      } else {
        const body: CreateTratamientoRequest = {
          nombre: nombre.trim(),
          pacienteId: Number(pacienteId),
          estado: estado ? (estado as EstadoTratamiento) : null,
        };
        saved = await api.post<TratamientoResponse>('/tratamiento', body);
      }
      toast.success(editing ? 'Cambios guardados' : 'Tratamiento creado');
      onSaved(saved);
    } catch (error) {
      form.fromApiError(error);
    } finally {
      setBusy(false);
    }
  };

  const pacienteOptions = (dir.pacientes ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));
  const profesionalOptions = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));

  return (
    <Modal
      open={open}
      title={editing ? 'Editar tratamiento' : 'Nuevo tratamiento'}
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
      <FormField label="Paciente" required error={form.errorFor('pacienteId')}>
        <Select
          value={pacienteId}
          options={pacienteOptions}
          placeholder="Selecciona un paciente"
          onChange={(v) => {
            setPacienteId(v);
            form.clearField('pacienteId');
          }}
        />
      </FormField>
      {editing ? (
        <FormField label="Profesional" required error={form.errorFor('profesionalId')}>
          <Select
            value={profesionalId}
            options={profesionalOptions}
            placeholder="Selecciona un profesional"
            onChange={(v) => {
              setProfesionalId(v);
              form.clearField('profesionalId');
            }}
          />
        </FormField>
      ) : (
        <p className="muted">Profesional: {displayName}</p>
      )}
      <FormField
        label="Estado"
        required={editing}
        optional={!editing}
        hint={editing ? undefined : 'Si no lo indicas, En curso.'}
        error={form.errorFor('estado')}
      >
        <Select
          value={estado}
          options={ESTADO_OPTIONS}
          placeholder={editing ? undefined : 'Sin indicar'}
          onChange={(v) => {
            setEstado(v);
            form.clearField('estado');
          }}
        />
      </FormField>
    </Modal>
  );
}
