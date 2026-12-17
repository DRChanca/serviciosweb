import type { NavIcon } from '../routes';

const PATHS: Record<NavIcon | 'plus' | 'back' | 'search' | 'close', string> = {
  home: 'M3 10L12 3 21 10V21H15V14H9V21H3Z',
  calendar: 'M3 5H21V21H3ZM7 3V7M17 3V7M3 10H21M8 15H12',
  treatment: 'M4 13L13 4A5 5 0 0 1 20 11L11 20A5 5 0 0 1 4 13ZM9 8L16 15',
  directory: 'M9 3H15V9H21V15H15V21H9V15H3V9H9Z',
  profile: 'M8 7a4 4 0 1 0 8 0a4 4 0 1 0-8 0M4 21q0-12 16-6v6',
  patients: 'M3 4H21V20H3ZM7 9H11M7 14H17',
  payroll: 'M5 3H19V21L15 19L12 21L9 19L5 21ZM9 9H15M9 13H14',
  car: 'M3 17V11L6 5H18L21 11V17ZM3 11H21M6 17V20M18 17V20M7 14H8M16 14H17',
  plus: 'M12 5V19M5 12H19',
  back: 'M19 12H5M11 6L5 12 11 18',
  search: 'M10 4a6 6 0 1 0 0 12a6 6 0 1 0 0-12M15 15L20 20',
  close: 'M6 6L18 18M18 6L6 18',
};

export type IconName = keyof typeof PATHS;

/** Icono de trazo 20 px, siempre decorativo. */
export function Icon({ name, className }: { name: IconName; className?: string }) {
  return (
    <svg aria-hidden="true" focusable="false" className={className ? `icon ${className}` : 'icon'} viewBox="0 0 24 24">
      <path d={PATHS[name]} />
    </svg>
  );
}

const LEAF = 'M11 1H21V6Q21 14 11 14Z';

/** Marca de Clínica Tilo: cuatro hojas que forman una cruz en negativo. */
export function BrandMark() {
  return (
    <svg aria-hidden="true" focusable="false" className="mark" viewBox="0 0 32 32" fill="currentColor">
      {[0, 90, 180, 270].map((deg) => (
        <path key={deg} transform={`rotate(${deg} 16 16)`} d={LEAF} />
      ))}
    </svg>
  );
}
