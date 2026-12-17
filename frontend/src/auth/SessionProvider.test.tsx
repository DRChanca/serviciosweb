import { render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { SessionProvider } from './SessionProvider';
import { sessionStore } from './sessionStore';
import { useSession } from './useSession';

function Probe() {
  const s = useSession();
  return (
    <p data-testid="probe">
      {s.status}|{s.notice ?? '-'}|{s.profileStatus}|{s.profesionalId ?? '-'}
    </p>
  );
}

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  sessionStore.reset();
  vi.stubGlobal('fetch', fetchMock);
  fetchMock.mockReset();
});
afterEach(() => vi.unstubAllGlobals());

function seed(rol: 'MEDICO' | 'PACIENTE', expiresIn = 3600) {
  sessionStore.start({ accessToken: 't', tokenType: 'Bearer', expiresIn, user: { id: 7, username: 'u', rol } });
}

describe('SessionProvider', () => {
  it('revalida con /auth/me y resuelve la ficha profesional por usuarioId', async () => {
    seed('MEDICO');
    fetchMock.mockImplementation(async (url) => {
      if (String(url).endsWith('/auth/me')) return json(200, { id: 7, username: 'u', rol: 'MEDICO' });
      return json(200, [
        { id: 3, tipo: 'MEDICO', nombre: 'Luis', numeroRegistro: 'X', maxCoches: 2, usuarioId: 7 },
        { id: 4, tipo: 'ENFERMERO', nombre: 'Marta', numeroRegistro: null, maxCoches: 1, usuarioId: 9 },
      ]);
    });
    render(
      <SessionProvider>
        <Probe />
      </SessionProvider>,
    );
    expect(screen.getByTestId('probe')).toHaveTextContent('restoring');
    await waitFor(() => expect(screen.getByTestId('probe')).toHaveTextContent('authenticated|-|ready|3'));
  });

  it('cuenta desaparecida (404 en /auth/me) cierra sesión con aviso', async () => {
    seed('PACIENTE');
    fetchMock.mockResolvedValue(json(404, { status: 404, message: 'Usuario no encontrado', path: '/clinica/auth/me' }));
    render(
      <SessionProvider>
        <Probe />
      </SessionProvider>,
    );
    await waitFor(() => expect(screen.getByTestId('probe')).toHaveTextContent('anonymous|account-gone'));
  });

  it('token caducado por tiempo cierra sin llamar al servidor', async () => {
    seed('PACIENTE', -1);
    render(
      <SessionProvider>
        <Probe />
      </SessionProvider>,
    );
    await waitFor(() => expect(screen.getByTestId('probe')).toHaveTextContent('anonymous|expired'));
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('paciente sin ficha (404 en /paciente/me) queda como missing', async () => {
    seed('PACIENTE');
    fetchMock.mockImplementation(async (url) =>
      String(url).endsWith('/auth/me')
        ? json(200, { id: 7, username: 'u', rol: 'PACIENTE' })
        : json(404, { status: 404, message: 'No existe', path: '/clinica/paciente/me' }),
    );
    render(
      <SessionProvider>
        <Probe />
      </SessionProvider>,
    );
    await waitFor(() => expect(screen.getByTestId('probe')).toHaveTextContent('authenticated|-|missing'));
  });
});
