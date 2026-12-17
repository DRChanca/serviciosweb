import type { Rol } from './api/types';

// Mapa de rutas de la SPA (docs/diseno.md, «Rutas y navegación»). Lo usan el router, el menú y el
// retorno tras login. Las pantallas enlazan entre dominios solo mediante `paths`.

export const P: readonly Rol[] = ['PACIENTE'];
export const S: readonly Rol[] = ['MEDICO', 'ENFERMERO'];
export const M: readonly Rol[] = ['MEDICO'];
export const E: readonly Rol[] = ['ENFERMERO'];
export const A: readonly Rol[] = ['PACIENTE', 'MEDICO', 'ENFERMERO'];

export const paths = {
  root: '/',
  login: '/login',
  registro: '/registro',
  inicio: '/inicio',
  perfil: '/perfil',
  misCitas: '/mis-citas',
  /** Abre el diálogo de pedir cita, con profesional preseleccionado opcional. */
  pedirCita: (profesionalId?: number) =>
    profesionalId ? `/mis-citas?nueva=1&profesionalId=${profesionalId}` : '/mis-citas?nueva=1',
  misTratamientos: '/mis-tratamientos',
  miTratamiento: (id: number) => `/mis-tratamientos/${id}`,
  profesionales: '/profesionales',
  profesional: (id: number) => `/profesionales/${id}`,
  pacientes: '/pacientes',
  paciente: (id: number) => `/pacientes/${id}`,
  agenda: '/agenda',
  agendaDe: (profesionalId: number) => `/agenda?profesionalId=${profesionalId}`,
  tratamientos: '/tratamientos',
  tratamiento: (id: number) => `/tratamientos/${id}`,
  tratamientosDe: (profesionalId: number) => `/tratamientos?profesionalId=${profesionalId}`,
  nominas: '/nominas',
  nomina: (id: number) => `/nominas/${id}`,
  nominasDe: (profesionalId: number) => `/nominas?profesionalId=${profesionalId}`,
  misNominas: '/mis-nominas',
  miNomina: (id: number) => `/mis-nominas/${id}`,
  misCoches: '/mis-coches',
  forbidden: '/403',
} as const;

/** Lista y detalle de tratamientos según el rol. */
export const tratamientoPaths = (rol: Rol | null) =>
  rol === 'PACIENTE'
    ? { list: paths.misTratamientos, detail: paths.miTratamiento }
    : { list: paths.tratamientos, detail: paths.tratamiento };

/** Lista y detalle de nóminas según el rol. */
export const nominaPaths = (rol: Rol | null) =>
  rol === 'ENFERMERO' ? { list: paths.misNominas, detail: paths.miNomina } : { list: paths.nominas, detail: paths.nomina };

/** Prefijos protegidos y roles que los pueden ver. Rutas «/x» cubren también «/x/:id». */
export const ROUTE_ACCESS: readonly { prefix: string; roles: readonly Rol[] }[] = [
  { prefix: paths.inicio, roles: A },
  { prefix: paths.perfil, roles: P },
  { prefix: paths.misCitas, roles: P },
  { prefix: paths.misTratamientos, roles: P },
  { prefix: paths.profesionales, roles: A },
  { prefix: paths.pacientes, roles: S },
  { prefix: paths.agenda, roles: S },
  { prefix: paths.tratamientos, roles: S },
  { prefix: paths.nominas, roles: M },
  { prefix: paths.misNominas, roles: E },
  { prefix: paths.misCoches, roles: S },
];

/** ¿Puede este rol abrir esta ruta interna? Rutas desconocidas → false. */
export function canAccess(path: string, rol: Rol): boolean {
  const pathname = path.split(/[?#]/)[0].replace(/\/+$/, '') || '/';
  const entry = ROUTE_ACCESS.find((r) => pathname === r.prefix || pathname.startsWith(`${r.prefix}/`));
  return !!entry && entry.roles.includes(rol);
}

export type NavIcon = 'home' | 'calendar' | 'treatment' | 'directory' | 'profile' | 'patients' | 'payroll' | 'car';

export interface NavEntry {
  to: string;
  label: string;
  icon: NavIcon;
}

export function navItemsFor(rol: Rol): NavEntry[] {
  if (rol === 'PACIENTE') {
    return [
      { to: paths.inicio, label: 'Inicio', icon: 'home' },
      { to: paths.misCitas, label: 'Mis citas', icon: 'calendar' },
      { to: paths.misTratamientos, label: 'Mis tratamientos', icon: 'treatment' },
      { to: paths.profesionales, label: 'Profesionales', icon: 'directory' },
      { to: paths.perfil, label: 'Mi perfil', icon: 'profile' },
    ];
  }
  return [
    { to: paths.inicio, label: 'Inicio', icon: 'home' },
    { to: paths.agenda, label: 'Agenda', icon: 'calendar' },
    { to: paths.pacientes, label: 'Pacientes', icon: 'patients' },
    { to: paths.profesionales, label: 'Profesionales', icon: 'directory' },
    { to: paths.tratamientos, label: 'Tratamientos', icon: 'treatment' },
    rol === 'MEDICO'
      ? { to: paths.nominas, label: 'Nóminas', icon: 'payroll' }
      : { to: paths.misNominas, label: 'Mis nóminas', icon: 'payroll' },
    { to: paths.misCoches, label: 'Mis coches', icon: 'car' },
  ];
}
