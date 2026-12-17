import { useEffect, useRef, useState, type ReactNode } from 'react';
import { useLocation } from 'react-router';
import type { Rol } from '../api/types';
import { ROL_LABEL } from '../lib/format';
import { paths, type NavEntry } from '../routes';
import { Brand } from './Brand';
import { isSectionActive, NavItem } from './NavItem';

export interface AppShellProps {
  /** Nombre visible de la persona (ficha propia o username). */
  userName: string;
  role: Rol;
  items: readonly NavEntry[];
  onLogout: () => void;
  children: ReactNode;
}

/**
 * Barra lateral fija de 238 px con menú por rol y cuenta al pie. Hasta 800 px, cabecera en flujo con
 * botón «Menú» que se cierra al navegar o con Escape. Mueve el foco al h1 en cada navegación.
 */
export function AppShell({ userName, role, items, onLogout, children }: AppShellProps) {
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const menuButton = useRef<HTMLButtonElement>(null);
  const firstRender = useRef(true);

  useEffect(() => {
    setOpen(false);
    if (firstRender.current) {
      firstRender.current = false;
      return;
    }
    const id = window.requestAnimationFrame(() => {
      document.querySelector<HTMLElement>('[data-page-title]')?.focus();
    });
    return () => window.cancelAnimationFrame(id);
  }, [pathname]);

  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
        menuButton.current?.focus();
      }
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open]);

  return (
    <div className="shell">
      <a className="skip-link" href="#main">
        Saltar al contenido
      </a>
      <aside className={open ? 'sidebar is-open' : 'sidebar'}>
        <div className="row between">
          <Brand to={paths.inicio} />
          <button
            ref={menuButton}
            type="button"
            className="mobile-menu"
            aria-expanded={open}
            aria-controls="menu"
            onClick={() => setOpen((v) => !v)}
          >
            Menú
          </button>
        </div>
        <nav id="menu" className="nav" aria-label="Principal">
          {items.map((item) => (
            <NavItem key={item.to} {...item} active={isSectionActive(pathname, item.to)} />
          ))}
        </nav>
        <div className="account stack tight">
          <span>{userName}</span>
          <small>{ROL_LABEL[role]}</small>
          <button type="button" className="btn btn-link" onClick={onLogout}>
            Cerrar sesión
          </button>
        </div>
      </aside>
      <main id="main" className="main stack" tabIndex={-1}>
        {children}
      </main>
    </div>
  );
}
