import { useEffect, useState } from 'react';
import type { NominaRequest, NominaResponse } from '../../api/types';
import { Button, FormAlert, FormField, Modal, Select, TextInput, useToast } from '../../components';
import { useDirectory } from '../../hooks/useDirectory';
import { useFormErrors } from '../../hooks/useFormErrors';
import { validateSelect } from '../../lib/validation';
import { createNomina, importeInput, MSG_IMPORTE, parseImporte, updateNomina } from './api';

type Field = 'profesionalId' | 'dineroAlMes';

export interface NominaDialogProps {
  open: boolean;
  /** Sin nómina: alta. Con nómina (cargada por GET /nomina/{id}): edición. */
  nomina?: NominaResponse;
  /** Profesional preseleccionado en el alta. */
  profesionalId?: number | null;
  onClose: () => void;
  onSaved: (nomina: NominaResponse) => void;
}

export function NominaDialog({ open, nomina, profesionalId: preset, onClose, onSaved }: NominaDialogProps) {
  const toast = useToast();
  const dir = useDirectory();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [profesionalId, setProfesionalId] = useState('');
  const [importe, setImporte] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    const id = nomina?.profesionalId ?? preset;
    setProfesionalId(id ? String(id) : '');
    setImporte(nomina ? importeInput(nomina.dineroAlMes) : '');
    clear();
  }, [open, nomina, preset, clear]);

  const validate = () => ({
    profesionalId: validateSelect(profesionalId),
    dineroAlMes: parseImporte(importe) === null ? MSG_IMPORTE : undefined,
  });

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    setBusy(true);
    try {
      // PUT completo: siempre se envían ambos campos.
      const body: NominaRequest = { dineroAlMes: parseImporte(importe)!, profesionalId: Number(profesionalId) };
      const saved = nomina ? await updateNomina(nomina.id, body) : await createNomina(body);
      toast.success(nomina ? 'Cambios guardados' : 'Nómina creada');
      onSaved(saved);
    } catch (error) {
      form.fromApiError(error);
    } finally {
      setBusy(false);
    }
  };

  const opciones = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));

  return (
    <Modal
      open={open}
      title={nomina ? 'Editar nómina' : 'Nueva nómina'}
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
      <FormAlert
        message={form.formError}
        fieldErrors={form.fieldErrors}
        labels={{ profesionalId: 'Profesional', dineroAlMes: 'Importe mensual' }}
      />
      <FormField label="Profesional" required error={form.errorFor('profesionalId')}>
        <Select
          value={profesionalId}
          options={opciones}
          placeholder="Selecciona un profesional"
          onChange={(v) => {
            setProfesionalId(v);
            form.clearField('profesionalId');
          }}
        />
      </FormField>
      <FormField
        label="Importe mensual (€)"
        required
        error={form.errorFor('dineroAlMes')}
        hint="Admite coma o punto decimal, hasta dos decimales."
      >
        <TextInput
          value={importe}
          inputMode="decimal"
          onChange={(v) => {
            setImporte(v);
            form.clearField('dineroAlMes');
          }}
          onBlur={() => form.setField('dineroAlMes', validate().dineroAlMes)}
        />
      </FormField>
    </Modal>
  );
}
