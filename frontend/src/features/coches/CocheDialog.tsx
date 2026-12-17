import { useEffect, useState } from 'react';
import { isConflict } from '../../api/client';
import { Button, FormAlert, FormField, Modal, TextInput, useToast } from '../../components';
import { useFormErrors } from '../../hooks/useFormErrors';
import { validateText } from '../../lib/validation';
import { addCoche } from './api';

type Field = 'matricula';

export interface CocheDialogProps {
  open: boolean;
  onClose: () => void;
  onSaved: () => void;
  /** Tras un 409 el cupo o la lista pueden haber cambiado: se recargan. */
  onConflict: () => void;
}

export function CocheDialog({ open, onClose, onSaved, onConflict }: CocheDialogProps) {
  const toast = useToast();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [matricula, setMatricula] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    setMatricula('');
    clear();
  }, [open, clear]);

  const normalizada = matricula.trim().toUpperCase();
  const validate = () => ({ matricula: validateText(matricula, { required: true, max: 20 }) });

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    setBusy(true);
    try {
      await addCoche({ matricula: normalizada });
      toast.success('Coche añadido');
      onSaved();
    } catch (error) {
      form.fromApiError(error);
      if (isConflict(error)) onConflict();
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      open={open}
      title="Añadir coche"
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
            Añadir coche
          </Button>
        </>
      }
    >
      <FormAlert message={form.formError} fieldErrors={form.fieldErrors} labels={{ matricula: 'Matrícula' }} />
      <FormField
        label="Matrícula"
        required
        error={form.errorFor('matricula')}
        hint={normalizada ? `Se guardará como ${normalizada}. Máximo 20 caracteres.` : 'Máximo 20 caracteres.'}
      >
        <TextInput
          value={matricula}
          onChange={(v) => {
            setMatricula(v);
            form.clearField('matricula');
          }}
          onBlur={() => form.setField('matricula', validate().matricula)}
          maxLength={20}
          autoComplete="off"
        />
      </FormField>
    </Modal>
  );
}
