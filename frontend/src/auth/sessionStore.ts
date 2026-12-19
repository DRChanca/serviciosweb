import type { AuthResponse, UserProfileResponse } from '../api/types';

export interface StoredSession {
  accessToken: string;
  user: UserProfileResponse;
  expiresAt: number;
}

export type SessionNotice = 'expired' | 'account-gone';
export type ClearReason = 'logout' | 'expired' | 'account-gone';

export interface SessionState {
  session: StoredSession | null;
  notice: SessionNotice | null;
  returnTo: string | null;
  generation: number;
  lastClear: ClearReason | null;
}

const SESSION_KEY = 'clinica.session';
const RETURN_KEY = 'clinica.returnTo';
const PUBLIC_PATHS = ['/login', '/registro'];

type Listener = () => void;
const listeners = new Set<Listener>();
let abortController = new AbortController();

function storage(): Storage | null {
  try {
    return window.sessionStorage;
  } catch {
    return null;
  }
}

function readStoredSession(): StoredSession | null {
  const raw = storage()?.getItem(SESSION_KEY);
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as StoredSession;
    if (typeof parsed.accessToken !== 'string' || typeof parsed.expiresAt !== 'number' || !parsed.user) return null;
    return parsed;
  } catch {
    return null;
  }
}

let state: SessionState = {
  session: readStoredSession(),
  notice: null,
  returnTo: storage()?.getItem(RETURN_KEY) ?? null,
  generation: 0,
  lastClear: null,
};

function emit(next: Partial<SessionState>) {
  state = { ...state, ...next };
  listeners.forEach((l) => l());
}

function persist(session: StoredSession | null, returnTo: string | null) {
  const s = storage();
  if (!s) return;
  if (session) s.setItem(SESSION_KEY, JSON.stringify(session));
  else s.removeItem(SESSION_KEY);
  if (returnTo) s.setItem(RETURN_KEY, returnTo);
  else s.removeItem(RETURN_KEY);
}

export function isSafeReturnPath(path: string | null | undefined): path is string {
  if (!path || !path.startsWith('/') || path.startsWith('//') || path.includes('\\')) return false;
  const pathname = path.split(/[?#]/)[0];
  return !PUBLIC_PATHS.includes(pathname) && pathname !== '/';
}

export const sessionStore = {
  getState: (): SessionState => state,

  subscribe(listener: Listener): () => void {
    listeners.add(listener);
    return () => listeners.delete(listener);
  },

  getToken(): string | null {
    return state.session?.accessToken ?? null;
  },

  getSignal(): AbortSignal {
    return abortController.signal;
  },

  start(auth: AuthResponse, now = Date.now()) {
    const session: StoredSession = {
      accessToken: auth.accessToken,
      user: auth.user,
      expiresAt: now + auth.expiresIn * 1000,
    };
    persist(session, state.returnTo);
    emit({ session, notice: null, generation: state.generation + 1, lastClear: null });
  },

  updateUser(user: UserProfileResponse) {
    if (!state.session) return;
    const session = { ...state.session, user };
    persist(session, state.returnTo);
    emit({ session });
  },

  clear(reason: ClearReason, currentPath?: string) {
    if (!state.session) {
      if (reason === 'logout' && state.returnTo) {
        persist(null, null);
        emit({ returnTo: null });
      }
      return;
    }
    abortController.abort();
    abortController = new AbortController();
    let returnTo: string | null = null;
    if (reason === 'expired') {
      const path = currentPath ?? currentLocation();
      returnTo = isSafeReturnPath(path) ? path : null;
    }
    persist(null, returnTo);
    emit({
      session: null,
      notice: reason === 'logout' ? null : reason,
      returnTo,
      generation: state.generation + 1,
      lastClear: reason,
    });
  },

  setReturnTo(path: string | null) {
    const returnTo = isSafeReturnPath(path) ? path : null;
    if (returnTo === state.returnTo) return;
    persist(state.session, returnTo);
    emit({ returnTo });
  },

  takeReturnTo(): string | null {
    const value = state.returnTo;
    if (value) {
      persist(state.session, null);
      emit({ returnTo: null });
    }
    return value;
  },

  dismissNotice() {
    if (state.notice) emit({ notice: null });
  },

  reset() {
    abortController.abort();
    abortController = new AbortController();
    persist(null, null);
    state = { session: null, notice: null, returnTo: null, generation: state.generation + 1, lastClear: null };
    listeners.forEach((l) => l());
  },
};

function currentLocation(): string {
  try {
    return window.location.pathname + window.location.search;
  } catch {
    return '/';
  }
}
