import type { ReactNode } from 'react';

/** Fondo de acceso: tarjeta centrada (.auth > .card.stack). */
export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <main className="auth">
      <div className="card stack">{children}</div>
    </main>
  );
}
