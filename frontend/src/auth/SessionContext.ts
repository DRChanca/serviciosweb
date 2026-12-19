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
  displayName: string;
  login: (username: string, password: string) => Promise<void>;
  register: (request: RegisterRequest) => Promise<void>;
  logout: () => void;
  reloadProfile: () => void;
  dismissNotice: () => void;
  takeReturnTo: () => string | null;
}

export const SessionContext = createContext<SessionContextValue | null>(null);
