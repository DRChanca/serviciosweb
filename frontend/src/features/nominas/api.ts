import { api } from '../../api/client';
import type { NominaRequest, NominaResponse } from '../../api/types';

export const listNominas = (signal?: AbortSignal) => api.get<NominaResponse[]>('/nomina', { signal });

export const listNominasDe = (profesionalId: number, signal?: AbortSignal) =>
  api.get<NominaResponse[]>(`/nomina/profesional/${profesionalId}`, { signal });

export const getNomina = (id: number, signal?: AbortSignal) => api.get<NominaResponse>(`/nomina/${id}`, { signal });

export const createNomina = (body: NominaRequest) => api.post<NominaResponse>('/nomina', body);

export const updateNomina = (id: number, body: NominaRequest) => api.put<NominaResponse>(`/nomina/${id}`, body);

export const deleteNomina = (id: number) => api.delete(`/nomina/${id}`);

export const MSG_IMPORTE = 'Introduce un importe entre 0 y 99.999.999,99 € con hasta dos decimales';

/** Acepta coma o punto como separador decimal. Devuelve null si no es un importe válido. */
export function parseImporte(value: string): number | null {
  const v = value.trim().replace(',', '.');
  if (!/^\d{1,8}(\.\d{1,2})?$/.test(v)) return null;
  return Number(v);
}

export const importeInput = (n: number) => n.toFixed(2).replace('.', ',');
