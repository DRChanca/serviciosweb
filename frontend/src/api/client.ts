import { sessionStore } from '../auth/sessionStore';
import type { ApiErrorBody } from './types';

export const API_BASE = '/api/v1/clinica';

export const MSG_CONNECTION = 'No se ha podido conectar con el servidor';
export const MSG_FORBIDDEN_ACTION = 'No tienes permiso para realizar esta acción';
export const MSG_FORBIDDEN_RESOURCE = 'El recurso no existe o no te pertenece';
export const MSG_NOT_FOUND = 'No se ha encontrado el registro';
export const MSG_PARKING_UNAVAILABLE = 'El servicio de parking no está disponible ahora mismo. Inténtalo más tarde.';
export const MSG_SESSION_EXPIRED = 'Tu sesión ha caducado';

/**
 * - `network`: sin respuesta (red caída, servidor apagado).
 * - `server`: 405, 5xx o respuesta que no es un ApiError de clínica. Mensaje genérico.
 * - `parking`: 502 de /profesional/coche/** (Garaje no responde).
 * - `unauthorized`: 401 con sesión; ya se ha cerrado la sesión.
 * - `forbidden`: 403.
 * - `client`: resto de 4xx con ApiError (400, 404, 409…). `message` es el del servidor.
 */
export type ApiErrorKind = 'network' | 'server' | 'parking' | 'unauthorized' | 'forbidden' | 'client';

export class ApiError extends Error {
  override readonly name = 'ApiError';
  readonly status: number;
  readonly kind: ApiErrorKind;
  readonly fieldErrors?: Record<string, string>;
  /** Mensaje original del servidor, si lo hubo. No se muestra cuando `kind` es server o parking. */
  readonly serverMessage?: string;

  constructor(init: {
    status: number;
    kind: ApiErrorKind;
    message: string;
    fieldErrors?: Record<string, string>;
    serverMessage?: string;
  }) {
    super(init.message);
    this.status = init.status;
    this.kind = init.kind;
    this.fieldErrors = init.fieldErrors;
    this.serverMessage = init.serverMessage;
  }

  get hasFieldErrors(): boolean {
    return !!this.fieldErrors && Object.keys(this.fieldErrors).length > 0;
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

export function isAbortError(error: unknown): boolean {
  return (
    typeof error === 'object' &&
    error !== null &&
    'name' in error &&
    (error as { name: unknown }).name === 'AbortError'
  );
}

export const isStatus = (error: unknown, status: number) => isApiError(error) && error.status === status;
export const isNotFound = (error: unknown) => isStatus(error, 404);
export const isConflict = (error: unknown) => isStatus(error, 409);
export const isForbidden = (error: unknown) => isStatus(error, 403);

/** Mensaje mostrable para cualquier error (también los que no son ApiError). */
export function errorMessage(error: unknown): string {
  return isApiError(error) ? error.message : MSG_CONNECTION;
}

export type QueryValue = string | number | boolean | null | undefined;
export type Query = Record<string, QueryValue>;

export interface RequestOptions {
  query?: Query;
  signal?: AbortSignal;
  /** false en login y registro: ni se envía Bearer ni un 401 cierra la sesión. */
  auth?: boolean;
}

function buildUrl(path: string, query?: Query): string {
  const url = API_BASE + (path.startsWith('/') ? path : `/${path}`);
  if (!query) return url;
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null) continue;
    const text = String(value);
    if (text.trim() === '') continue;
    params.append(key, text);
  }
  const qs = params.toString();
  return qs ? `${url}?${qs}` : url;
}

function linkSignals(signals: (AbortSignal | undefined)[]): AbortSignal | undefined {
  const active = signals.filter((s): s is AbortSignal => !!s);
  if (active.length <= 1) return active[0];
  const controller = new AbortController();
  for (const s of active) {
    if (s.aborted) {
      controller.abort(s.reason);
      break;
    }
    s.addEventListener('abort', () => controller.abort(s.reason), { once: true });
  }
  return controller.signal;
}

function isApiErrorBody(value: unknown): value is ApiErrorBody {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as ApiErrorBody).message === 'string' &&
    typeof (value as ApiErrorBody).status === 'number'
  );
}

async function readBody(response: Response): Promise<{ json: unknown; isJson: boolean; empty: boolean }> {
  const text = await response.text().catch(() => '');
  if (text.trim() === '') return { json: undefined, isJson: false, empty: true };
  const type = response.headers.get('content-type') ?? '';
  if (!type.includes('json')) return { json: undefined, isJson: false, empty: false };
  try {
    return { json: JSON.parse(text), isJson: true, empty: false };
  } catch {
    return { json: undefined, isJson: false, empty: false };
  }
}

function toApiError(status: number, body: unknown, path: string): ApiError {
  const apiBody = isApiErrorBody(body) ? body : undefined;
  const serverMessage = apiBody?.message;

  if (status === 502 && apiBody && path.startsWith('/profesional/coche')) {
    return new ApiError({ status, kind: 'parking', message: MSG_PARKING_UNAVAILABLE, serverMessage });
  }
  if (status >= 500 || status === 405 || !apiBody) {
    return new ApiError({ status, kind: 'server', message: MSG_CONNECTION, serverMessage });
  }
  if (status === 403) {
    return new ApiError({ status, kind: 'forbidden', message: MSG_FORBIDDEN_ACTION, serverMessage });
  }
  const fieldErrors =
    apiBody.fieldErrors && Object.keys(apiBody.fieldErrors).length > 0 ? apiBody.fieldErrors : undefined;
  return new ApiError({ status, kind: 'client', message: apiBody.message, fieldErrors, serverMessage });
}

async function request<T>(method: string, path: string, body: unknown, options: RequestOptions = {}): Promise<T> {
  const useAuth = options.auth !== false;
  const token = useAuth ? sessionStore.getToken() : null;
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (token) headers.Authorization = `Bearer ${token}`;

  const signal = linkSignals([options.signal, token ? sessionStore.getSignal() : undefined]);

  let response: Response;
  try {
    response = await fetch(buildUrl(path, options.query), {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
      credentials: 'omit',
    });
  } catch (error) {
    if (isAbortError(error)) throw error;
    throw new ApiError({ status: 0, kind: 'network', message: MSG_CONNECTION });
  }

  if (response.status === 401 && useAuth) {
    if (token) sessionStore.clear('expired');
    throw new ApiError({ status: 401, kind: 'unauthorized', message: MSG_SESSION_EXPIRED });
  }

  const parsed = await readBody(response);

  if (!response.ok) throw toApiError(response.status, parsed.json, path);

  if (parsed.empty) return undefined as T;
  if (!parsed.isJson) throw new ApiError({ status: response.status, kind: 'server', message: MSG_CONNECTION });
  return parsed.json as T;
}

export const api = {
  get: <T>(path: string, options?: RequestOptions) => request<T>('GET', path, undefined, options),
  post: <T>(path: string, body?: unknown, options?: RequestOptions) => request<T>('POST', path, body ?? {}, options),
  put: <T>(path: string, body: unknown, options?: RequestOptions) => request<T>('PUT', path, body, options),
  delete: (path: string, options?: RequestOptions) => request<void>('DELETE', path, undefined, options),
};

/** Segmento de ruta seguro (p. ej. matrícula). */
export const segment = (value: string | number) => encodeURIComponent(String(value));
