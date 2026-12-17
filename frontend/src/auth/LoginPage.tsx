import { useState, type FormEvent } from 'react';
import { Link } from 'react-router';
import { isStatus } from '../api/client';
import { AuthLayout, Brand, Button, FormAlert, FormField, TextInput } from '../components';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useFormErrors } from '../hooks/useFormErrors';
import { validateText } from '../lib/validation';
import { paths } from '../routes';
import { SessionNoticeBanner } from './SessionNoticeBanner';
import { useSession } from './useSession';

type Field = 'username' | 'password';

export function LoginPage() {
  useDocumentTitle('Iniciar sesión');
  const { login } = useSession();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const form = useFormErrors<Field>();

  const validate = () => ({
    username: validateText(username, { required: true }),
    password: password === '' ? validateText('', { required: true }) : undefined,
  });

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    if (busy || !form.setLocal(validate())) return;
    setBusy(true);
    try {
      await login(username, password);
      // PublicOnly redirige al destino guardado o a /inicio.
    } catch (error) {
      form.fromApiError(error, { messages: { 401: 'Usuario o contraseña incorrectos' } });
      if (isStatus(error, 401)) setPassword('');
      setBusy(false);
    }
  };

  return (
    <AuthLayout>
      <Brand to={paths.login} />
      <h1>Iniciar sesión</h1>
      <SessionNoticeBanner />
      <form ref={form.formRef} className="stack" noValidate onSubmit={onSubmit}>
        <FormAlert message={form.formError} />
        <FormField label="Usuario" error={form.errorFor('username')} required>
          <TextInput
            value={username}
            onChange={(v) => {
              setUsername(v);
              form.clearField('username');
            }}
            onBlur={() => form.setField('username', validate().username)}
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
          />
        </FormField>
        <FormField label="Contraseña" error={form.errorFor('password')} required>
          <TextInput
            type="password"
            value={password}
            onChange={(v) => {
              setPassword(v);
              form.clearField('password');
            }}
            onBlur={() => form.setField('password', validate().password)}
            autoComplete="current-password"
          />
        </FormField>
        <Button type="submit" variant="primary" loading={busy} loadingText="Entrando…">
          Entrar
        </Button>
      </form>
      <div className="row between">
        ¿Primera visita?
        <Link to={paths.registro}>Crear cuenta</Link>
      </div>
    </AuthLayout>
  );
}
