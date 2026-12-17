import { Link } from 'react-router';
import { paths } from '../routes';
import { Card } from './Card';
import { PageHeader } from './PageHeader';

/** 404 de la SPA con sesión (dentro del AppShell). Sin sesión se usa NotFoundPublic. */
export function NotFoundPage() {
  return (
    <>
      <PageHeader title="404 · Página no encontrada" />
      <Card>
        <p>La dirección no corresponde a ninguna pantalla.</p>
        <Link to={paths.inicio}>Volver al inicio</Link>
      </Card>
    </>
  );
}
