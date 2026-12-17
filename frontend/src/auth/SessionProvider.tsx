import { useCallback, useEffect, useMemo, useState, useSyncExternalStore, type ReactNode } from 'react';
import { api, isAbortError, isApiError, isNotFound } from '../api/client';
import { getMiPaciente, getMiProfesional, getProfesionales, subscribeDirectory } from '../api/directory';
import type {
  AuthResponse,
  PacienteResponse,
  ProfesionalResponse,
  RegisterRequest,
  UserProfileResponse,
} from '../api/types';
import { canAccess } from '../routes';
import { SessionContext, type ProfileStatus, type SessionContextValue } from './SessionContext';
import { sessionStore } from './sessionStore';

interface ProfileState {
  status: ProfileStatus;
  paciente: PacienteResponse | null;
  profesional: ProfesionalResponse | null;
}

const EMPTY_PROFILE: ProfileState = { status: 'idle', paciente: null, profesional: null };

export function SessionProvider({ children }: { children: ReactNode }) {
  const store = useSyncExternalStore(sessionStore.subscribe, sessionStore.getState);
  const session = store.session;
  const [verifiedGeneration, setVerifiedGeneration] = useState<number | null>(null);
  const [profile, setProfile] = useState<ProfileState>(EMPTY_PROFILE);
  const [profileTick, setProfileTick] = useState(0);

  const user = session?.user ?? null;
  const role = user?.rol ?? null;
  const isStaff = role === 'MEDICO' || role === 'ENFERMERO';
  const verified = !!session && verifiedGeneration === store.generation;

  // Restauración tras recarga: revalidar con /auth/me.
  useEffect(() => {
    if (!session || verified) return;
    if (session.expiresAt <= Date.now()) {
      sessionStore.clear('expired');
      return;
    }
    const controller = new AbortController();
    const generation = store.generation;
    api
      .get<UserProfileResponse>('/auth/me', { signal: controller.signal })
      .then((me) => {
        sessionStore.updateUser(me);
        setVerifiedGeneration(generation);
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) return;
        if (isNotFound(error)) sessionStore.clear('account-gone');
        else if (isApiError(error) && error.kind === 'unauthorized') return;
        // Red o servidor caído: se mantiene la sesión guardada.
        else setVerifiedGeneration(generation);
      });
    return () => controller.abort();
  }, [session, verified, store.generation]);

  // Caducidad absoluta.
  useEffect(() => {
    if (!session) return;
    const remaining = session.expiresAt - Date.now();
    // setTimeout admite como máximo ~24,8 días.
    const id = window.setTimeout(() => sessionStore.clear('expired'), Math.max(0, Math.min(remaining, 2 ** 31 - 1)));
    return () => window.clearTimeout(id);
  }, [session]);

  // El perfil de profesional sale del directorio: recalcular tras invalidarlo.
  useEffect(() => {
    if (!isStaff) return;
    return subscribeDirectory(() => setProfileTick((t) => t + 1));
  }, [isStaff]);

  useEffect(() => {
    if (!verified || !user) {
      setProfile(EMPTY_PROFILE);
      return;
    }
    let cancelled = false;
    setProfile((p) => ({ ...p, status: p.status === 'ready' ? 'ready' : 'loading' }));
    const load: Promise<ProfileState> =
      user.rol === 'PACIENTE'
        ? getMiPaciente().then(
            (paciente) => ({ status: 'ready', paciente, profesional: null }),
            (error: unknown) => {
              if (isNotFound(error)) return { status: 'missing', paciente: null, profesional: null };
              throw error;
            },
          )
        : getMiProfesional(user.id).then((profesional) =>
            profesional
              ? { status: 'ready', paciente: null, profesional }
              : { status: 'missing', paciente: null, profesional: null },
          );
    load
      .then((next) => !cancelled && setProfile(next))
      .catch((error: unknown) => {
        if (!cancelled && !isAbortError(error)) setProfile({ status: 'error', paciente: null, profesional: null });
      });
    return () => {
      cancelled = true;
    };
  }, [verified, user?.id, user?.rol, profileTick]);

  const start = useCallback((auth: AuthResponse) => {
    setVerifiedGeneration(sessionStore.getState().generation + 1);
    sessionStore.start(auth);
  }, []);

  const login = useCallback(
    async (username: string, password: string) => {
      const auth = await api.post<AuthResponse>('/auth/login', { username: username.trim(), password }, { auth: false });
      start(auth);
    },
    [start],
  );

  const register = useCallback(
    async (request: RegisterRequest) => {
      const auth = await api.post<AuthResponse>('/auth/register', request, { auth: false });
      start(auth);
    },
    [start],
  );

  const logout = useCallback(() => sessionStore.clear('logout'), []);

  const reloadProfile = useCallback(() => {
    if (user?.rol === 'PACIENTE') void getMiPaciente({ force: true }).catch(() => undefined);
    else void getProfesionales({ force: true }).catch(() => undefined);
    setProfileTick((t) => t + 1);
  }, [user?.rol]);

  const takeReturnTo = useCallback(() => {
    const path = sessionStore.takeReturnTo();
    const current = sessionStore.getState().session?.user.rol;
    return path && current && canAccess(path, current) ? path : null;
  }, []);

  const value = useMemo<SessionContextValue>(() => {
    const status = !session ? 'anonymous' : verified ? 'authenticated' : 'restoring';
    const name = profile.paciente?.nombre ?? profile.profesional?.nombre ?? user?.username ?? '';
    return {
      status,
      user,
      role,
      isStaff,
      notice: store.notice,
      profileStatus: profile.status,
      paciente: profile.paciente,
      profesional: profile.profesional,
      pacienteId: profile.paciente?.id ?? null,
      profesionalId: profile.profesional?.id ?? null,
      displayName: name,
      login,
      register,
      logout,
      reloadProfile,
      dismissNotice: sessionStore.dismissNotice,
      takeReturnTo,
    };
  }, [session, verified, user, role, isStaff, store.notice, profile, login, register, logout, reloadProfile, takeReturnTo]);

  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}
