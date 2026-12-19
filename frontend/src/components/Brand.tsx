import { Link } from 'react-router';
import { BrandMark } from './Icon';

export function Brand({ to }: { to: string }) {
  return (
    <Link className="brand" to={to}>
      <BrandMark />
      Clínica
    </Link>
  );
}
