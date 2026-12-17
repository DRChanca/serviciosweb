import { render, screen } from '@testing-library/react';
import { MemoryRouter, useLocation, useRoutes, type RouteObject } from 'react-router';
import { beforeEach, describe, expect, it } from 'vitest';
import type { Rol } from '../api/types';
import { canAccess } from '../routes';
import { PublicOnly, RequireAuth, RequireOwnProfile, RequireRole } from './guards';
import { SessionContext, type SessionContextValue } from './SessionContext';
import { sessionStore } from './sessionStore';

function session(overrides: Partial<SessionContextValue> = {}): SessionContextValue {
  const role = (overrides.role ?? null) as Rol | null;
  return {
    status: role ? 'authenticated' : 'anonymous',
    user: role ? { id: 1, username: 'u', rol: role } : null,
    role,
    isStaff: role === 'MEDICO' || role === 'ENFERMERO',
    notice: null,
    profileStatus: 'ready',
    paciente: null,
    profesional: null,
    pacienteId: null,
    profesionalId: null,
    displayName: 'u',
    login: async () => {},
    register: async () => {},
    logout: () => {},
    reloadProfile: () => {},
    dismissNotice: () => {},
    takeReturnTo: () => null,
    ...overrides,
  };
}

const routes: RouteObject[] = [
  {
    element: <PublicOnly />,
    children: [{ path: '/login', element: <h1>Login</h1> }],
  },
  {
    element: <RequireAuth />,
    children: [
      { path: '/inicio', element: <h1>Inicio</h1> },
      {
        element: <RequireRole roles={['MEDICO']} />,
        children: [{ path: '/nominas', element: <h1>Nóminas</h1> }],
      },
      {
        element: <RequireRole roles={['PACIENTE']} />,
        children: [
          {
            element: <RequireOwnProfile title="Mis citas" />,
            children: [{ path: '/mis-citas', element: <h1>Citas</h1> }],
          },
        ],
      },
    ],
  },
  { path: '/403', element: <h1>Prohibido</h1> },
];

// El router de datos choca en jsdom con el AbortSignal de Node; MemoryRouter ejercita los mismos guards.
function App() {
  const element = useRoutes(routes);
  const location = useLocation();
  return (
    <>
      {element}
      <div data-testid="location">{location.pathname}</div>
    </>
  );
}

function renderAt(path: string, value: SessionContextValue) {
  render(
    <SessionContext.Provider value={value}>
      <MemoryRouter initialEntries={[path]}>
        <App />
      </MemoryRouter>
    </SessionContext.Provider>,
  );
  return { pathname: () => screen.getByTestId('location').textContent };
}

beforeEach(() => sessionStore.reset());

describe('guards de rutas', () => {
  it('sin sesión va a /login y guarda el destino', async () => {
    const router = renderAt('/nominas?profesionalId=3', session());
    expect(await screen.findByRole('heading', { name: 'Login' })).toBeInTheDocument();
    expect(router.pathname()).toBe('/login');
    expect(sessionStore.getState().returnTo).toBe('/nominas?profesionalId=3');
  });

  it('mientras se restaura no monta la ruta privada', () => {
    renderAt('/inicio', session({ status: 'restoring', role: 'MEDICO' }));
    expect(screen.queryByRole('heading', { name: 'Inicio' })).not.toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Recuperando la sesión…');
  });

  it('rol incorrecto muestra /403', async () => {
    const router = renderAt('/nominas', session({ role: 'ENFERMERO' }));
    expect(await screen.findByRole('heading', { name: 'Prohibido' })).toBeInTheDocument();
    expect(router.pathname()).toBe('/403');
  });

  it('rol correcto ve la pantalla', async () => {
    renderAt('/nominas', session({ role: 'MEDICO' }));
    expect(await screen.findByRole('heading', { name: 'Nóminas' })).toBeInTheDocument();
  });

  it('con sesión, /login vuelve al destino guardado si el rol puede verlo', async () => {
    sessionStore.setReturnTo('/nominas');
    const router = renderAt('/login', session({ role: 'MEDICO' }));
    expect(await screen.findByRole('heading', { name: 'Nóminas' })).toBeInTheDocument();
    expect(router.pathname()).toBe('/nominas');
  });

  it('con sesión, un destino no autorizado para el rol lleva a /inicio', async () => {
    sessionStore.setReturnTo('/nominas');
    const router = renderAt('/login', session({ role: 'PACIENTE' }));
    expect(await screen.findByRole('heading', { name: 'Inicio' })).toBeInTheDocument();
    expect(router.pathname()).toBe('/inicio');
  });

  it('paciente sin ficha ve el aviso en lugar de la pantalla', async () => {
    renderAt('/mis-citas', session({ role: 'PACIENTE', profileStatus: 'missing' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Tu cuenta no tiene ficha de paciente');
    expect(screen.queryByRole('heading', { name: 'Citas' })).not.toBeInTheDocument();
  });
});

describe('canAccess', () => {
  it('aplica el mapa de rutas por rol', () => {
    expect(canAccess('/pacientes/5', 'ENFERMERO')).toBe(true);
    expect(canAccess('/pacientes/5', 'PACIENTE')).toBe(false);
    expect(canAccess('/mis-nominas/2', 'MEDICO')).toBe(false);
    expect(canAccess('/nominas?profesionalId=1', 'MEDICO')).toBe(true);
    expect(canAccess('/profesionales/3', 'PACIENTE')).toBe(true);
    expect(canAccess('/desconocida', 'MEDICO')).toBe(false);
  });
});
