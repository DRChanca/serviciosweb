import { Link } from 'react-router';
import { useSession } from '../../auth/useSession';
import { Card, Icon, PageHeader } from '../../components';
import { ROL_LABEL } from '../../lib/format';
import { navItemsFor, paths } from '../../routes';

export function InicioPage() {
  const { user, role } = useSession();
  if (!user || !role) return null;
  const secciones = navItemsFor(role).filter((item) => item.to !== paths.inicio);

  return (
    <>
      <PageHeader context={role === 'PACIENTE' ? 'Área de paciente' : 'Área profesional'} title="Inicio" />
      <Card featured>
        <h2>Hola, {user.username}</h2>
        <p>
          Has iniciado sesión como <strong>{ROL_LABEL[role]}</strong>.
        </p>
      </Card>
      <Card title="Secciones">
        <ul className="stack tight">
          {secciones.map((item) => (
            <li key={item.to}>
              <Link to={item.to} className="row tight">
                <Icon name={item.icon} />
                {item.label}
              </Link>
            </li>
          ))}
        </ul>
      </Card>
    </>
  );
}
