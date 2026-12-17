import { sessionStore } from '../auth/sessionStore';
import { api } from './client';
import type { PacienteResponse, ProfesionalResponse, TipoProfesional } from './types';

// Listas compartidas para resolver nombres (RF-02) y para selectores. Se cachean durante la sesión
// y se invalidan tras altas, ediciones o bajas. La caché se vacía sola al cambiar de sesión.

type Entry<T> = { promise: Promise<T>; generation: number };
type Listener = () => void;

let profesionales: Entry<ProfesionalResponse[]> | null = null;
let pacientes: Entry<PacienteResponse[]> | null = null;
let miPaciente: Entry<PacienteResponse> | null = null;
let version = 0;
const listeners = new Set<Listener>();

function fresh<T>(entry: Entry<T> | null): entry is Entry<T> {
  return !!entry && entry.generation === sessionStore.getState().generation;
}

function remember<T>(load: () => Promise<T>, set: (entry: Entry<T> | null) => void): Entry<T> {
  const entry: Entry<T> = { promise: load(), generation: sessionStore.getState().generation };
  set(entry);
  // Un fallo no debe quedarse cacheado.
  entry.promise.catch(() => set(null));
  return entry;
}

function notify() {
  version += 1;
  listeners.forEach((l) => l());
}

export const byNombre = (a: { nombre: string }, b: { nombre: string }) =>
  a.nombre.localeCompare(b.nombre, 'es-ES', { sensitivity: 'base' });

/** GET /profesional (cualquier rol). Ordenado por nombre. */
export function getProfesionales(options: { force?: boolean } = {}): Promise<ProfesionalResponse[]> {
  if (!options.force && fresh(profesionales)) return profesionales.promise;
  return remember(
    () => api.get<ProfesionalResponse[]>('/profesional').then((list) => [...list].sort(byNombre)),
    (e) => (profesionales = e),
  ).promise;
}

/** GET /paciente (solo personal). Ordenado por nombre. */
export function getPacientes(options: { force?: boolean } = {}): Promise<PacienteResponse[]> {
  if (!options.force && fresh(pacientes)) return pacientes.promise;
  return remember(
    () => api.get<PacienteResponse[]>('/paciente').then((list) => [...list].sort(byNombre)),
    (e) => (pacientes = e),
  ).promise;
}

/** GET /paciente/me (solo PACIENTE). Rechaza con ApiError 404 si la cuenta no tiene ficha. */
export function getMiPaciente(options: { force?: boolean } = {}): Promise<PacienteResponse> {
  if (!options.force && fresh(miPaciente)) return miPaciente.promise;
  return remember(() => api.get<PacienteResponse>('/paciente/me'), (e) => (miPaciente = e)).promise;
}

/** No existe GET /profesional/me: se busca el profesional cuyo usuarioId es el id de la cuenta. */
export async function getMiProfesional(usuarioId: number): Promise<ProfesionalResponse | null> {
  const list = await getProfesionales();
  return list.find((p) => p.usuarioId === usuarioId) ?? null;
}

/** GET /profesional/{id}. Sin caché: las fichas deben verse actualizadas. */
export function getProfesional(id: number, signal?: AbortSignal): Promise<ProfesionalResponse> {
  return api.get<ProfesionalResponse>(`/profesional/${id}`, { signal });
}

/** GET /paciente/{id}. */
export function getPaciente(id: number, signal?: AbortSignal): Promise<PacienteResponse> {
  return api.get<PacienteResponse>(`/paciente/${id}`, { signal });
}

/**
 * Búsqueda de profesionales. Con texto usa /profesional/buscar (subcadena, sin distinguir caja, con acentos);
 * sin texto, el listado completo cacheado. `tipo` filtra en el cliente.
 */
export async function searchProfesionales(
  nombre: string,
  tipo?: TipoProfesional,
  signal?: AbortSignal,
): Promise<ProfesionalResponse[]> {
  const q = nombre.trim();
  const list = q
    ? await api.get<ProfesionalResponse[]>('/profesional/buscar', { query: { nombre: q }, signal })
    : await getProfesionales();
  return list.filter((p) => !tipo || p.tipo === tipo).sort(byNombre);
}

/** Búsqueda de pacientes (solo personal). Sin texto devuelve el listado completo cacheado. */
export async function searchPacientes(nombre: string, signal?: AbortSignal): Promise<PacienteResponse[]> {
  const q = nombre.trim();
  const list = q
    ? await api.get<PacienteResponse[]>('/paciente/buscar', { query: { nombre: q }, signal })
    : await getPacientes();
  return [...list].sort(byNombre);
}

export function invalidateProfesionales() {
  profesionales = null;
  notify();
}

export function invalidatePacientes() {
  pacientes = null;
  miPaciente = null;
  notify();
}

export function invalidateDirectory() {
  profesionales = null;
  pacientes = null;
  miPaciente = null;
  notify();
}

/** Para hooks: se llama tras cada invalidación. */
export function subscribeDirectory(listener: Listener): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

export const getDirectoryVersion = () => version;

/** Nombre de una lista por id, o «#id» si no está. */
export function nombreDe(list: readonly { id: number; nombre: string }[] | undefined, id: number | null | undefined): string {
  if (id === null || id === undefined) return '—';
  return list?.find((x) => x.id === id)?.nombre ?? `#${id}`;
}
