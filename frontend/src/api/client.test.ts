import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { sessionStore } from '../auth/sessionStore';
import { api, ApiError, MSG_CONNECTION, MSG_FORBIDDEN_ACTION, MSG_PARKING_UNAVAILABLE } from './client';

function jsonResponse(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const apiError = (status: number, message: string, extra: Record<string, unknown> = {}) => ({
  timestamp: '2026-12-14T09:12:33.481Z',
  status,
  error: 'x',
  message,
  path: '/clinica/x',
  ...extra,
});

const fetchMock = vi.fn<typeof fetch>();

beforeEach(() => {
  sessionStore.reset();
  fetchMock.mockReset();
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

async function catchError(promise: Promise<unknown>): Promise<ApiError> {
  try {
    await promise;
  } catch (error) {
    return error as ApiError;
  }
  throw new Error('se esperaba un error');
}

describe('api client', () => {
  it('usa la base relativa, envía Bearer y omite parámetros vacíos', async () => {
    sessionStore.start({ accessToken: 'tok', tokenType: 'Bearer', expiresIn: 3600, user: { id: 1, username: 'a', rol: 'MEDICO' } });
    fetchMock.mockResolvedValue(jsonResponse(200, []));
    await api.get('/cita/profesional/3', { query: { desde: '2027-01-15T00:00:00', hasta: '', x: undefined } });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/v1/clinica/cita/profesional/3?desde=2027-01-15T00%3A00%3A00');
    expect((init?.headers as Record<string, string>).Authorization).toBe('Bearer tok');
  });

  it('400 con fieldErrors conserva mensaje y errores por campo', async () => {
    fetchMock.mockResolvedValue(
      jsonResponse(400, apiError(400, 'Error de validación en la petición', { fieldErrors: { nombre: 'Obligatorio' } })),
    );
    const error = await catchError(api.post('/paciente', { nombre: '' }));
    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.kind).toBe('client');
    expect(error.message).toBe('Error de validación en la petición');
    expect(error.fieldErrors).toEqual({ nombre: 'Obligatorio' });
  });

  it('409 sin fieldErrors deja el mensaje del servidor', async () => {
    fetchMock.mockResolvedValue(jsonResponse(409, apiError(409, 'Ya existe un usuario con ese username')));
    const error = await catchError(api.post('/auth/register', {}, { auth: false }));
    expect(error.message).toBe('Ya existe un usuario con ese username');
    expect(error.fieldErrors).toBeUndefined();
  });

  it('403 usa el mensaje de permiso de la interfaz', async () => {
    fetchMock.mockResolvedValue(jsonResponse(403, apiError(403, 'Forbidden')));
    const error = await catchError(api.get('/nomina'));
    expect(error.kind).toBe('forbidden');
    expect(error.message).toBe(MSG_FORBIDDEN_ACTION);
  });

  it('5xx con HTML o vacío da el mensaje genérico de conexión', async () => {
    fetchMock.mockResolvedValueOnce(new Response('<html>Bad Gateway</html>', { status: 502, headers: { 'Content-Type': 'text/html' } }));
    const html = await catchError(api.get('/paciente'));
    expect(html.kind).toBe('server');
    expect(html.message).toBe(MSG_CONNECTION);

    fetchMock.mockResolvedValueOnce(new Response(null, { status: 504 }));
    const empty = await catchError(api.get('/paciente'));
    expect(empty.message).toBe(MSG_CONNECTION);
  });

  it('502 de parking se aísla con su propio mensaje', async () => {
    fetchMock.mockResolvedValue(jsonResponse(502, apiError(502, 'No se pudo comunicar con el servicio de parking')));
    const error = await catchError(api.get('/profesional/coche/dentro'));
    expect(error.kind).toBe('parking');
    expect(error.message).toBe(MSG_PARKING_UNAVAILABLE);
    expect(error.serverMessage).toBe('No se pudo comunicar con el servicio de parking');
  });

  it('fallo de red da status 0 y mensaje genérico', async () => {
    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'));
    const error = await catchError(api.get('/profesional'));
    expect(error.status).toBe(0);
    expect(error.kind).toBe('network');
    expect(error.message).toBe(MSG_CONNECTION);
  });

  it('204 devuelve undefined', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));
    await expect(api.delete('/cita/4')).resolves.toBeUndefined();
  });

  it('2xx con cuerpo no JSON es una respuesta inesperada', async () => {
    fetchMock.mockResolvedValue(new Response('<html></html>', { status: 200, headers: { 'Content-Type': 'text/html' } }));
    const error = await catchError(api.get('/paciente'));
    expect(error.kind).toBe('server');
  });

  it('401 con sesión la cierra una sola vez, guarda la ruta y aborta lo pendiente', async () => {
    window.history.pushState({}, '', '/pacientes/5?x=1');
    sessionStore.start({ accessToken: 'tok', tokenType: 'Bearer', expiresIn: 3600, user: { id: 1, username: 'a', rol: 'MEDICO' } });
    const pendingSignal = sessionStore.getSignal();
    const listener = vi.fn();
    const unsubscribe = sessionStore.subscribe(listener);

    fetchMock.mockImplementation(async () => jsonResponse(401, apiError(401, 'No autenticado')));
    const [a, b] = await Promise.all([catchError(api.get('/paciente')), catchError(api.get('/cita'))]);
    unsubscribe();

    expect(a.kind).toBe('unauthorized');
    expect(b.kind).toBe('unauthorized');
    expect(sessionStore.getState().session).toBeNull();
    expect(sessionStore.getState().notice).toBe('expired');
    expect(sessionStore.getState().returnTo).toBe('/pacientes/5?x=1');
    expect(window.sessionStorage.getItem('clinica.session')).toBeNull();
    expect(pendingSignal.aborted).toBe(true);
    expect(listener).toHaveBeenCalledTimes(1);
  });

  it('401 del login no toca la sesión', async () => {
    fetchMock.mockResolvedValue(jsonResponse(401, apiError(401, 'Credenciales inválidas')));
    const error = await catchError(api.post('/auth/login', { username: 'a', password: 'b' }, { auth: false }));
    expect(error.status).toBe(401);
    expect(sessionStore.getState().notice).toBeNull();
    const init = fetchMock.mock.calls[0][1];
    expect((init?.headers as Record<string, string>).Authorization).toBeUndefined();
  });
});
