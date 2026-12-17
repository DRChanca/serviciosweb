import { Card } from './Card';
import { EmptyState } from './EmptyState';
import { PageHeader } from './PageHeader';

/** Pantalla provisional: la sustituye el paquete de cada dominio. */
export function FeaturePlaceholder({ title, context }: { title: string; context?: string }) {
  return (
    <>
      <PageHeader title={title} context={context} />
      <Card>
        <EmptyState title="En construcción" description="Esta pantalla aún no está disponible." />
      </Card>
    </>
  );
}
