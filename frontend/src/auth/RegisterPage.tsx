import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import type { RegisterRequest, Rol } from '../api/types';
import { AuthLayout, Brand, Button, FormAlert, FormField, Select, TextInput } from '../components';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useFormErrors } from '../hooks/useFormErrors';
import { ROL_LABEL } from '../lib/format';
import { validateText } from '../lib/validation';
import { paths } from '../routes';
import { sessionStore } from './sessionStore';
import { useSession } from './useSession';

type Field = 'rol' | 'numeroRegistro' | 'nombre' | 'username' | 'password' | 'confirm';

const ROL_OPTIONS = (['PACIENTE', 'MEDICO', 'ENFERMERO'] as const).map((r) => ({ value: r, label: ROL_LABEL[r] }));

const LABELS: Record<Field, string> = {
  rol: 'Tipo de cuenta',
  numeroRegistro: 'Número de registro',
  nombre: 'Nombre',
  username: 'Usuario',
  password: 'Contraseña',
  confirm: 'Confirmar contraseña',
};

const MSG_PASSWORD = 'Usa entre 6 y 100 caracteres';

export function RegisterPage() {
  useDocumentTitle('Crear cuenta');
  const { register } = useSession();
  const [values, setValues] = useState({
    rol: 'PACIENTE' as Rol,
    numeroRegistro: '',
    nombre: '',
    username: '',
    password: '',
    confirm: '',
  });
  const [busy, setBusy] = useState(false);
  const form = useFormErrors<Field>();
  const isMedico = values.rol === 'MEDICO';

  const set = (field: Field, value: string) => {
    setValues((v) => ({ ...v, [field]: value }));
    form.clearField(field);
  };

  const validateField = (field: Field, v = values): string | undefined => {
    switch (field) {
      case 'numeroRegistro':
        return v.rol === 'MEDICO' ? validateText(v.numeroRegistro, { required: true, max: 100 }) : undefined;
      case 'nombre':
        return validateText(v.nombre, { max: 150 });
      case 'username':
        return validateText(v.username, { required: true, max: 100 });
      case 'password':
        if (v.password === '') return validateText('', { required: true });
        return v.password.length < 6 || v.password.length > 100 ? MSG_PASSWORD : undefined;
      case 'confirm':
        if (v.confirm === '') return validateText('', { required: true });
        return v.confirm !== v.password ? 'Las contraseñas no coinciden' : undefined;
      default:
        return undefined;
    }
  };

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy) return;
    const fields: Field[] = ['numeroRegistro', 'nombre', 'username', 'password', 'confirm'];
    const local = Object.fromEntries(fields.map((f) => [f, validateField(f)])) as Partial<Record<Field, string>>;
    if (!form.setLocal(local)) return;

    const request: RegisterRequest = {
      username: values.username.trim(),
      password: values.password,
      rol: values.rol,
    };
    if (values.nombre.trim()) request.nombre = values.nombre.trim();
    if (isMedico) request.numeroRegistro = values.numeroRegistro.trim();

    setBusy(true);
    try {
      // El alta lleva siempre a /inicio (diseno.md), no al destino guardado.
      sessionStore.setReturnTo(null);
      await register(request);
    } catch (error) {
      form.fromApiError(error);
      setBusy(false);
    }
  };

  const blur = (field: Field) => () => form.setField(field, validateField(field));

  return (
    <AuthLayout>
      <Brand to={paths.login} />
      <h1>Crear cuenta</h1>
      <form ref={form.formRef} className="stack" noValidate onSubmit={onSubmit}>
        <FormAlert message={form.formError} fieldErrors={form.fieldErrors} labels={LABELS} />
        <FormField label={LABELS.rol} error={form.errorFor('rol')} required>
          <Select
            value={values.rol}
            options={ROL_OPTIONS}
            onChange={(v) => {
              setValues((prev) => ({ ...prev, rol: v as Rol, numeroRegistro: '' }));
              form.clearField('numeroRegistro');
            }}
          />
        </FormField>
        {isMedico && (
          <FormField
            label={LABELS.numeroRegistro}
            hint="Número de colegiado. Máximo 100 caracteres."
            error={form.errorFor('numeroRegistro')}
            required
          >
            <TextInput
              value={values.numeroRegistro}
              onChange={(v) => set('numeroRegistro', v)}
              onBlur={blur('numeroRegistro')}
              maxLength={100}
            />
          </FormField>
        )}
        <FormField
          label={LABELS.nombre}
          optional
          hint="Si lo dejas vacío se usará tu usuario."
          error={form.errorFor('nombre')}
        >
          <TextInput
            value={values.nombre}
            onChange={(v) => set('nombre', v)}
            onBlur={blur('nombre')}
            autoComplete="name"
            maxLength={150}
          />
        </FormField>
        <FormField
          label={LABELS.username}
          hint="Se guardará en minúsculas y sin espacios en los extremos."
          error={form.errorFor('username')}
          required
        >
          <TextInput
            value={values.username}
            onChange={(v) => set('username', v)}
            onBlur={blur('username')}
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            maxLength={100}
          />
        </FormField>
        <FormField label={LABELS.password} hint="De 6 a 100 caracteres." error={form.errorFor('password')} required>
          <TextInput
            type="password"
            value={values.password}
            onChange={(v) => set('password', v)}
            onBlur={blur('password')}
            autoComplete="new-password"
          />
        </FormField>
        <FormField label={LABELS.confirm} error={form.errorFor('confirm')} required>
          <TextInput
            type="password"
            value={values.confirm}
            onChange={(v) => set('confirm', v)}
            onBlur={blur('confirm')}
            autoComplete="new-password"
          />
        </FormField>
        <Button type="submit" variant="primary" loading={busy} loadingText="Creando cuenta…">
          Crear cuenta
        </Button>
      </form>
      <div className="row between">
        ¿Ya tienes cuenta?
        <Link to={paths.login}>Iniciar sesión</Link>
      </div>
    </AuthLayout>
  );
}
