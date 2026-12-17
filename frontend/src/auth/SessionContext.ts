import { createContext } from 'react';
import type {
  PacienteResponse,
  ProfesionalResponse,
  RegisterRequest,
  Rol,
  UserProfileResponse,
} from '../api/types';
import type { SessionNotice } from './sessionStore';

export type SessionStatus = 'restoring' | 'authenticated' | 'anonymous';

/**
 * Ficha propia: paciente (rol PACIENTE) o profesional (personal).
 * `missing`: la cuenta no tiene ficha vinculada. `error`: no se pudo cargar (red, 5xx).
 */
export type ProfileStatus = 'idle' | 'loading' | 'ready' | 'missing' | 'error';

export interface SessionContextValue {
  status: SessionStatus;
  user: UserProfileResponse | null;
  role: Rol | null;
  isStaff: boolean;
  notice: SessionNotice | null;
  profileStatus: ProfileStatus;
  paciente: PacienteResponse | null;
  profesional: ProfesionalResponse | null;
  pacienteId: number | null;
  profesionalId: number | null;
  /** Nombre de la ficha propia, o el username si no hay ficha. */
  displayName: string;
  login: (username: string, password: string) => Promise<void>;
  register: (request: RegisterRequest) => Promise<void>;
  logout: () => void;
  reloadProfile: () => void;
  dismissNotice: () => void;
  /** Ruta guardada antes de ir al login, si el rol actual puede verla. La olvida al leerla. */
  takeReturnTo: () => string | null;
}

export const SessionContext = createContext<SessionContextValue | null>(null);
