import { api, segment } from '../../api/client';
import type { AddCocheRequest, EstanciaParkingResponse, MatriculaParkingResponse } from '../../api/types';

export const getMisCoches = (signal?: AbortSignal) =>
  api.get<MatriculaParkingResponse[]>('/profesional/coche', { signal });

export const addCoche = (body: AddCocheRequest) => api.post<MatriculaParkingResponse>('/profesional/coche', body);

export const deleteCoche = (matricula: string) => api.delete(`/profesional/coche/${segment(matricula)}`);

export const getCochesDentro = (signal?: AbortSignal) =>
  api.get<EstanciaParkingResponse[]>('/profesional/coche/dentro', { signal });

export const getHistorial = (signal?: AbortSignal) =>
  api.get<EstanciaParkingResponse[]>('/profesional/coche/historial', { signal });
