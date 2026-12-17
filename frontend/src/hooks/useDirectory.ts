import { useCallback, useEffect, useState, useSyncExternalStore } from 'react';
import {
  getDirectoryVersion,
  getPacientes,
  getProfesionales,
  invalidateDirectory,
  nombreDe,
  subscribeDirectory,
} from '../api/directory';
import { isAbortError } from '../api/client';
import type { PacienteResponse, ProfesionalResponse } from '../api/types';
import { useSession } from '../auth/useSession';

export interface DirectoryState {
  profesionales: ProfesionalResponse[] | undefined;
  /** Personal: todos los pacientes. Paciente: solo su propia ficha (si existe). */
  pacientes: PacienteResponse[] | undefined;
  loading: boolean;
  error: unknown;
  profesionalNombre: (id: number | null | undefined) => string;
  pacienteNombre: (id: number | null | undefined) => string;
  profesional: (id: number | null | undefined) => ProfesionalResponse | undefined;
  paciente: (id: number | null | undefined) => PacienteResponse | undefined;
  /** Fuerza recarga de las listas (invalida la caché común). */
  reload: () => void;
}

/** Listas para resolver nombres por id y alimentar selectores. Se actualiza tras invalidaciones. */
export function useDirectory(): DirectoryState {
  const { role, paciente: ownPaciente } = useSession();
  const version = useSyncExternalStore(subscribeDirectory, getDirectoryVersion);
  const isStaff = role === 'MEDICO' || role === 'ENFERMERO';
  const [state, setState] = useState<{
    profesionales?: ProfesionalResponse[];
    pacientes?: PacienteResponse[];
    loading: boolean;
    error: unknown;
  }>({ loading: true, error: null });

  useEffect(() => {
    if (!role) return;
    let cancelled = false;
    setState((s) => ({ ...s, loading: true }));
    Promise.all([getProfesionales(), isStaff ? getPacientes() : Promise.resolve(undefined)])
      .then(([profesionales, pacientes]) => {
        if (!cancelled) setState({ profesionales, pacientes, loading: false, error: null });
      })
      .catch((error: unknown) => {
        if (!cancelled && !isAbortError(error)) setState((s) => ({ ...s, loading: false, error }));
      });
    return () => {
      cancelled = true;
    };
  }, [role, isStaff, version]);

  const pacientes = isStaff ? state.pacientes : ownPaciente ? [ownPaciente] : [];

  const reload = useCallback(() => invalidateDirectory(), []);

  return {
    profesionales: state.profesionales,
    pacientes,
    loading: state.loading,
    error: state.error,
    profesionalNombre: (id) => nombreDe(state.profesionales, id),
    pacienteNombre: (id) => nombreDe(pacientes, id),
    profesional: (id) => state.profesionales?.find((p) => p.id === id),
    paciente: (id) => pacientes?.find((p) => p.id === id),
    reload,
  };
}
