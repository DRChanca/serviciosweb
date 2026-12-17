import { Link } from 'react-router';
import { MSG_FORBIDDEN_ACTION } from '../api/client';
import { paths } from '../routes';
import { Card } from './Card';
import { PageHeader } from './PageHeader';

/** 403 · rol incorrecto. Se muestra dentro del AppShell. */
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
