import { Link } from 'react-router';
import { MSG_FORBIDDEN_ACTION } from '../api/client';
import { paths } from '../routes';
import { Card } from './Card';
import { PageHeader } from './PageHeader';

export function ForbiddenPage() {
  return (
    <>
      <PageHeader title="403 · Acceso restringido" />
      <Card>
        <p>{MSG_FORBIDDEN_ACTION}.</p>
        <Link to={paths.inicio}>Volver al inicio</Link>
      </Card>
    </>
  );
}
