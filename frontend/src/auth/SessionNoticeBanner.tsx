import { MSG_SESSION_EXPIRED } from '../api/client';
import { useSession } from './useSession';

const TEXT = {
  expired: MSG_SESSION_EXPIRED,
  'account-gone': 'La cuenta ya no existe',
} as const;

/** Aviso en el login tras caducar la sesión o desaparecer la cuenta. */
export function SessionNoticeBanner() {
  const { notice, dismissNotice } = useSession();
  if (!notice) return null;
  return (
    <div className="alert notice" role="alert">
      <div className="row between">
        <span>{TEXT[notice]}</span>
        <button type="button" className="btn btn-ghost" onClick={dismissNotice}>
          Entendido
        </button>
      </div>
    </div>
  );
}
