import type { ReactNode } from 'react';

export function AuthLayout({ children }: { children: ReactNode }) {
  return (
    <main className="auth">
      <div className="card stack">{children}</div>
    </main>
  );
}
