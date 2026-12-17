import { useEffect, type ReactNode } from 'react';
import { Navigate, Outlet, useLocation } from 'react-router';
import type { Rol } from '../api/types';
import { Card, ErrorState, PageHeader, Skeleton } from '../components';
import { canAccess, paths } from '../routes';
import { sessionStore } from './sessionStore';
import { useSession } from './useSession';

/** Pantalla mientras se restaura la sesión guardada (no se montan rutas privadas antes). */
export function SessionLoading() {
  return (
    <main className="auth" aria-busy="true">
      <div className="card stack">
        <Skeleton rows={3} label="Recuperando la sesión…" />
      </div>
    </main>
  );
}

function RedirectToLogin() {
  const location = useLocation();
  const path = location.pathname + location.search;
  useEffect(() => {
    if (sessionStore.getState().lastClear !== 'logout') sessionStore.setReturnTo(path);
  }, [path]);
  return <Navigate to={paths.login} replace />;
}

/** Rutas privadas: espera la restauración y, sin sesión, guarda el destino y va a /login. */
export function RequireAuth({ children }: { children?: ReactNode }) {
  const { status } = useSession();
  if (status === 'restoring') return <SessionLoading />;
  if (status === 'anonymous') return <RedirectToLogin />;
  return <>{children ?? <Outlet />}</>;
}

/** Rol incorrecto → /403 (decisión del encargo en lugar de redirigir al inicio). */
export function RequireRole({ roles, children }: { roles: readonly Rol[]; children?: ReactNode }) {
  const { role } = useSession();
  if (!role || !roles.includes(role)) return <Navigate to={paths.forbidden} replace />;
  return <>{children ?? <Outlet />}</>;
}

export const MSG_NO_PACIENTE = 'Tu cuenta no tiene ficha de paciente. Contacta con la clínica';
export const MSG_NO_PROFESIONAL = 'Tu cuenta no tiene ficha profesional. Contacta con la clínica';

/**
 * Pantallas que dependen de la ficha propia (Mis citas, Mis tratamientos, Mis coches, Mis nóminas).
 * Si la cuenta no tiene ficha, muestra el aviso en lugar de la pantalla, también al entrar por URL.
 */
export function RequireOwnProfile({ title, children }: { title: string; children?: ReactNode }) {
  const { profileStatus, role, reloadProfile } = useSession();
  if (profileStatus === 'ready') return <>{children ?? <Outlet />}</>;
  return (
    <>
      <PageHeader title={title} />
      <Card>
        {profileStatus === 'missing' ? (
          <div className="alert" role="alert">
            {role === 'PACIENTE' ? MSG_NO_PACIENTE : MSG_NO_PROFESIONAL}
          </div>
        ) : profileStatus === 'error' ? (
          <ErrorState onRetry={reloadProfile} />
        ) : (
          <Skeleton rows={4} />
        )}
      </Card>
    </>
  );
}

/** /login y /registro: con sesión, vuelve al destino guardado si el rol lo permite o va a /inicio. */
export function PublicOnly({ children }: { children?: ReactNode }) {
  const { status, role } = useSession();
  if (status === 'restoring') return <SessionLoading />;
  if (status === 'authenticated' && role) {
    const saved = sessionStore.getState().returnTo;
    const target = saved && canAccess(saved, role) ? saved : paths.inicio;
    return <ClearReturnAndGo to={target} />;
  }
  return <>{children ?? <Outlet />}</>;
}

function ClearReturnAndGo({ to }: { to: string }) {
  useEffect(() => {
    sessionStore.setReturnTo(null);
  }, []);
  return <Navigate to={to} replace />;
}

/** «/»: inicio o login según la sesión. */
export function RootRedirect() {
  const { status } = useSession();
  if (status === 'restoring') return <SessionLoading />;
  return <Navigate to={status === 'authenticated' ? paths.inicio : paths.login} replace />;
}
