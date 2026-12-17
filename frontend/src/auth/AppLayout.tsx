import type { ReactNode } from 'react';
import { Outlet } from 'react-router';
import { AppShell } from '../components';
import { navItemsFor } from '../routes';
import { useSession } from './useSession';

/** AppShell conectado a la sesión: menú del rol, nombre y cierre de sesión. */
export function AppLayout({ children }: { children?: ReactNode }) {
  const { role, displayName, logout } = useSession();
  if (!role) return null;
  return (
    <AppShell userName={displayName} role={role} items={navItemsFor(role)} onLogout={logout}>
      {children ?? <Outlet />}
    </AppShell>
  );
}
