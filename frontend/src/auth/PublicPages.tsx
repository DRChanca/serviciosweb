import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { AuthLayout, Brand, ForbiddenPage, NotFoundPage } from '../components';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { paths } from '../routes';
import { AppLayout } from './AppLayout';
import { SessionLoading } from './guards';
import { useSession } from './useSession';

function PublicMessage({ title, text }: { title: string; text: string }) {
  useDocumentTitle(title);
  return (
    <AuthLayout>
      <Brand to={paths.login} />
      <h1>{title}</h1>
      <p>{text}</p>
      <div className="row between">
        <Link to={paths.login}>Iniciar sesión</Link>
        <Link to={paths.registro}>Crear cuenta</Link>
      </div>
    </AuthLayout>
  );
}

function WithShellIfAuthenticated({ authed, anonymous }: { authed: ReactNode; anonymous: ReactNode }) {
  const { status } = useSession();
  if (status === 'restoring') return <SessionLoading />;
  if (status === 'anonymous') return <>{anonymous}</>;
  return <AppLayout>{authed}</AppLayout>;
}

/** Ruta comodín: 404 dentro del shell con sesión, o tarjeta de acceso sin ella. */
export function NotFoundRoute() {
  return (
    <WithShellIfAuthenticated
      authed={<NotFoundPage />}
      anonymous={<PublicMessage title="404 · Página no encontrada" text="La dirección no corresponde a ninguna pantalla." />}
    />
  );
}

/** /403 accesible para todos. */
export function ForbiddenRoute() {
  return (
    <WithShellIfAuthenticated
      authed={<ForbiddenPage />}
      anonymous={<PublicMessage title="403 · Acceso restringido" text="Inicia sesión para continuar." />}
    />
  );
}
