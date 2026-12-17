import { Link } from 'react-router';
import { BrandMark } from './Icon';

/** Logotipo enlazado. Vuelve a `to` (inicio o login). */
export function Brand({ to }: { to: string }) {
  return (
    <Link className="brand" to={to}>
      <BrandMark />
      Clínica Tilo
    </Link>
  );
}
