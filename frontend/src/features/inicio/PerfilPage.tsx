import { api, isNotFound } from '../../api/client';
import type { PacienteResponse } from '../../api/types';
import { Card, ErrorState, PageHeader, Skeleton } from '../../components';
import { useAsync } from '../../hooks/useAsync';

export function PerfilPage() {
  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => api.get<PacienteResponse>('/paciente/me', { signal }),
    [],
  );

  return (
    <>
      <PageHeader context="Área de paciente" title="Mi perfil" />
      <Card title="Ficha de paciente" busy={loading}>
        {initialLoading ? (
          <Skeleton rows={3} />
        ) : error ? (
          isNotFound(error) ? (
            <ErrorState message="Tu cuenta no tiene ficha de paciente. Contacta con la clínica" />
          ) : (
            <ErrorState error={error} onRetry={reload} />
          )
        ) : data ? (
          <dl className="stack tight">
            <div>
              <dt className="muted">Id</dt>
              <dd>{data.id}</dd>
            </div>
            <div>
              <dt className="muted">Nombre</dt>
              <dd>{data.nombre}</dd>
            </div>
            <div>
              <dt className="muted">Id de usuario</dt>
              <dd>{data.usuarioId ?? '—'}</dd>
            </div>
          </dl>
        ) : null}
      </Card>
    </>
  );
}
