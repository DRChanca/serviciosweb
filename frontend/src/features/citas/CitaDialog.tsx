import { useEffect, useState } from 'react';
import { api, isNotFound } from '../../api/client';
import type { CitaResponse, CreateCitaRequest, UpdateCitaRequest } from '../../api/types';
import { Button, FormAlert, FormField, Modal, Select, DateTimeInput, useToast } from '../../components';
import { useDirectory } from '../../hooks/useDirectory';
import { useFormErrors } from '../../hooks/useFormErrors';
import { fromDateTimeInput, toDateTimeInput } from '../../lib/dates';
import { MSG_REQUIRED, validateSelect } from '../../lib/validation';

type Field = 'profesionalId' | 'pacienteId' | 'fecha';

const LABELS: Record<Field, string> = { profesionalId: 'Profesional', pacienteId: 'Paciente', fecha: 'Fecha y hora' };

export interface CitaDialogProps {
  open: boolean;
  /** Sin cita: pedir cita (POST, solo paciente). Con cita (cargada por GET /cita/{id}): edición (PUT). */
  cita?: CitaResponse;
  /** El personal edita también el paciente (obligatorio en su PUT). */
  staff?: boolean;
  /** Profesional preseleccionado al pedir cita. */
  profesionalId?: number;
  onClose: () => void;
  onSaved: (cita: CitaResponse) => void;
}

export function CitaDialog({ open, cita, staff = false, profesionalId, onClose, onSaved }: CitaDialogProps) {
  const toast = useToast();
  const dir = useDirectory();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [profesional, setProfesional] = useState('');
  const [paciente, setPaciente] = useState('');
  const [fecha, setFecha] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    setProfesional(String(cita?.profesionalId ?? profesionalId ?? ''));
    setPaciente(cita ? String(cita.pacienteId) : '');
    setFecha(toDateTimeInput(cita?.fecha));
    clear();
  }, [open, cita, profesionalId, clear]);

  const validate = () => ({
    profesionalId: validateSelect(profesional),
    pacienteId: staff && cita ? validateSelect(paciente) : undefined,
    fecha: fecha ? undefined : MSG_REQUIRED,
  });

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    const fechaValue = fromDateTimeInput(fecha);
    if (!fechaValue) return;
    setBusy(true);
    try {
      let saved: CitaResponse;
      if (cita) {
        // PUT completo: el paciente no envía pacienteId (el backend lo ignora); el personal sí, obligatorio.
        const body: UpdateCitaRequest = { profesionalId: Number(profesional), fecha: fechaValue };
        if (staff) body.pacienteId = Number(paciente);
        saved = await api.put<CitaResponse>(`/cita/${cita.id}`, body);
      } else {
        const body: CreateCitaRequest = { profesionalId: Number(profesional), fecha: fechaValue };
        saved = await api.post<CitaResponse>('/cita', body);
      }
      toast.success(cita ? 'Cambios guardados' : 'Cita creada');
      onSaved(saved);
    } catch (error) {
      // Un 404 puede deberse a un profesional o paciente borrado: refresca los selectores.
      if (isNotFound(error)) dir.reload();
      form.fromApiError(error);
    } finally {
      setBusy(false);
    }
  };

  const profesionalOptions = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));
  const pacienteOptions = (dir.pacientes ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));

  return (
    <Modal
      open={open}
      title={cita ? 'Editar cita' : 'Pedir cita'}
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
            {cita ? 'Guardar' : 'Confirmar cita'}
          </Button>
        </>
      }
    >
      <FormAlert message={form.formError} fieldErrors={form.fieldErrors} labels={LABELS} />
      <FormField label={LABELS.profesionalId} required error={form.errorFor('profesionalId')}>
        <Select
          value={profesional}
          options={profesionalOptions}
          placeholder="Selecciona un profesional"
          onChange={(v) => {
            setProfesional(v);
            form.clearField('profesionalId');
          }}
        />
      </FormField>
      {staff && cita && (
        <FormField label={LABELS.pacienteId} required error={form.errorFor('pacienteId')}>
          <Select
            value={paciente}
            options={pacienteOptions}
            placeholder="Selecciona un paciente"
            onChange={(v) => {
              setPaciente(v);
              form.clearField('pacienteId');
            }}
          />
        </FormField>
      )}
      <FormField label={LABELS.fecha} required error={form.errorFor('fecha')}>
        <DateTimeInput
          value={fecha}
          onChange={(v) => {
            setFecha(v);
            form.clearField('fecha');
          }}
        />
      </FormField>
    </Modal>
  );
}
