import { Link } from 'react-router';
import type { NavIcon } from '../routes';
import { Icon } from './Icon';

export interface NavItemProps {
  to: string;
  label: string;
  icon: NavIcon;
  active: boolean;
}

/** Enlace del menú lateral. aria-current=page solo en el activo (también en sus detalles). */
export function NavItem({ to, label, icon, active }: NavItemProps) {
  return (
    <Link className="nav-item" to={to} aria-current={active ? 'page' : undefined}>
      <Icon name={icon} />
      {label}
    </Link>
  );
}

/** ¿Está `pathname` en la sección `to` (ella misma o un detalle suyo)? */
export function isSectionActive(pathname: string, to: string): boolean {
  return pathname === to || pathname.startsWith(`${to}/`);
}
