# Guía para implementar pantallas

Base común del cliente web de Clínica Tilo. Léela antes de tocar tu carpeta. La fuente de verdad sigue siendo [requisitos.md](requisitos.md) (contrato de API) y [diseno.md](diseno.md) (pantallas, textos y patrones).

## Arrancar

```bash
npm install
npm run dev         # http://localhost:5173, proxy /api → http://localhost:8080 (gateway)
npm run typecheck   # tsc estricto
npm run test        # Vitest + Testing Library (jsdom)
npm run build       # typecheck + build de producción en dist/
```

Sin backend la app arranca: las cargas muestran «No se ha podido conectar con el servidor». Para ver el shell sin servidor, guarda en sessionStorage `tilo.session` = `{"accessToken":"x","expiresAt":<ms futuro>,"user":{"id":7,"username":"demo","rol":"MEDICO"}}` y recarga.

## Regla de propiedad

- Cada paquete escribe **solo** en `src/features/<dominio>/`. No edites `src/api`, `src/auth`, `src/components`, `src/hooks`, `src/lib`, `src/styles`, `src/routes.ts`, `src/router.tsx` ni la configuración. Si falta algo compartido, pídelo a Base.
- Las rutas ya están registradas. Sustituye el contenido del fichero provisional manteniendo **la ruta del fichero y el nombre exportado**.
- No importes pantallas ni componentes de otro dominio. Enlaza con `paths` (`src/routes.ts`) y comparte datos con el directorio (`src/api/directory.ts`).
- Nombres: componentes `PascalCase.tsx` con exportación nombrada, páginas con sufijo `Page`, hooks `useNombre.ts`, llamadas de tu dominio en `api.ts` sobre el cliente común, pruebas `Nombre.test.tsx`.
- Sin estilos nuevos: usa las clases de `base.css` (`.stack`, `.row`, `.between`, `.tight`, `.grow`, `.grid`, `.toolbar`, `.muted`, `.display`, `.right`, `.sr-only`, `.eyebrow`…). Si de verdad falta una clase, pídela a Base.
- Textos de interfaz en español, exactamente los de diseno.md cuando los da.

| Paquete | Ficheros provisionales (exportación = nombre del fichero) | Rutas |
|---|---|---|
| inicio | `InicioPage.tsx`, `PerfilPage.tsx` | `/inicio` (todos), `/perfil` (P) |
| pacientes | `PacientesPage.tsx`, `PacientePage.tsx` | `/pacientes`, `/pacientes/:id` (S) |
| profesionales | `ProfesionalesPage.tsx`, `ProfesionalPage.tsx` | `/profesionales`, `/profesionales/:id` (todos) |
| citas | `MisCitasPage.tsx`, `AgendaPage.tsx` (+ crea `CitaDialog.tsx`) | `/mis-citas` (P, admite `?nueva=1&profesionalId=`), `/agenda` (S) |
| tratamientos | `TratamientosPage.tsx`, `TratamientoPage.tsx` | `/mis-tratamientos[/:id]` (P), `/tratamientos[/:id]` (S) |
| nominas | `NominasPage.tsx`, `NominaPage.tsx` | `/nominas[/:id]` (M), `/mis-nominas[/:id]` (E) |
| coches | `MisCochesPage.tsx` | `/mis-coches` (S) |

P paciente, M médico, E enfermero, S ambos. Los guards ya hacen: sesión obligatoria, rol (si no, `/403`) y, en `/mis-citas`, `/mis-tratamientos*`, `/mis-coches` y `/mis-nominas*`, la ficha propia (si la cuenta no tiene ficha se muestra el aviso y tu página no se monta). Tu página puede asumir `pacienteId`/`profesionalId` no nulos **solo** en esas rutas. Lee el id de ruta con `useParams()` y conviértelo con `Number(id)`; si no es entero válido, trátalo como 404.

## Imports

```ts
import { api, ApiError, isNotFound, isConflict, isForbidden, isAbortError, errorMessage, segment,
         MSG_CONNECTION, MSG_FORBIDDEN_ACTION, MSG_FORBIDDEN_RESOURCE, MSG_NOT_FOUND, MSG_PARKING_UNAVAILABLE } from '../../api/client';
import type { CitaResponse, UpdateCitaRequest /* … */ } from '../../api/types';
import { getProfesionales, getPacientes, searchProfesionales, searchPacientes, getProfesional, getPaciente,
         invalidateProfesionales, invalidatePacientes, nombreDe } from '../../api/directory';
import { useSession } from '../../auth/useSession';
import { Button, Card, DataTable /* … */ } from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDirectory } from '../../hooks/useDirectory';
import { useFormErrors } from '../../hooks/useFormErrors';
import { useDebouncedValue } from '../../hooks/useDebouncedValue';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { formatDateTime, fromDateTimeInput /* … */ } from '../../lib/dates';
import { formatEuros, ESTADO_LABEL, TIPO_LABEL, ROL_LABEL, collator, includesText } from '../../lib/format';
import { validateText, validateSelect, validateOptionalId, parseOptionalId, MSG_REQUIRED, MSG_SELECT } from '../../lib/validation';
import { paths, tratamientoPaths, nominaPaths } from '../../routes';
```

## Referencia

### Cliente HTTP · `src/api/client.ts`

Rutas relativas a `/api/v1/clinica`. Añade Bearer, JSON de entrada y salida, y devuelve `undefined` en 204 o cuerpo vacío.

```ts
api.get<T>(path, { query?, signal? }): Promise<T>
api.post<T>(path, body?, opts?): Promise<T>
api.put<T>(path, body, opts?): Promise<T>
api.delete(path, opts?): Promise<void>
// query: Record<string, string|number|boolean|null|undefined>; omite null, undefined y ''.

const citas = await api.get<CitaResponse[]>(`/cita/profesional/${id}`, { query: dayRangeQuery(desde, hasta), signal });
await api.delete(`/profesional/coche/${segment(matricula)}`); // segment = encodeURIComponent
```

Todos los fallos son `ApiError { status, kind, message, fieldErrors?, serverMessage? }`, salvo la cancelación (`isAbortError`, ignórala).

| kind | Cuándo | message |
|---|---|---|
| `client` | 400, 404, 409… de clínica | el del servidor (mostrable) |
| `forbidden` | 403 | «No tienes permiso para realizar esta acción». Al consultar por id usa `MSG_FORBIDDEN_RESOURCE` |
| `unauthorized` | 401 con sesión | ya se ha cerrado la sesión y se irá a /login con «Tu sesión ha caducado». No hagas nada |
| `parking` | 502 de `/profesional/coche/**` | «El servicio de parking no está disponible ahora mismo. Inténtalo más tarde.» |
| `network`, `server` | red, 405, 5xx, cuerpo HTML o vacío | «No se ha podido conectar con el servidor» |

`errorMessage(err)` da el texto para cualquier error. `isNotFound`, `isConflict`, `isForbidden`, `isStatus(err, n)` comprueban el estado. Nunca muestres `error`, `path` ni trazas.

### Tipos · `src/api/types.ts`

Un tipo por DTO del contrato: `Rol`, `TipoProfesional`, `EstadoTratamiento`, `LocalDateTime`, `LocalDate`, `UserProfileResponse`, `AuthResponse`, `LoginRequest`, `RegisterRequest`, `PacienteRequest`, `PacienteResponse`, `CreateMedicoRequest`, `CreateEnfermeroRequest`, `UpdateProfesionalRequest`, `ProfesionalResponse`, `AddCocheRequest`, `MatriculaParkingResponse`, `EstanciaParkingResponse`, `CreateCitaRequest`, `UpdateCitaRequest`, `CitaResponse`, `CreateTratamientoRequest`, `UpdateTratamientoRequest`, `TratamientoResponse`, `NominaRequest`, `NominaResponse`, `ApiErrorBody`, y las listas `ROLES`, `STAFF_ROLES`, `ESTADOS_TRATAMIENTO`.

Las trampas del backend están en los tipos: `PacienteRequest.usuarioId` y `UpdateProfesionalRequest.usuarioId` son obligatorios (omitirlos desvincula) y `UpdateTratamientoRequest.profesionalId` también (omitirlo reasigna).

### Directorio · `src/api/directory.ts` y `useDirectory()`

Listas cacheadas durante la sesión para nombres y selectores. Ordenadas por nombre (es-ES).

```ts
getProfesionales({ force? }): Promise<ProfesionalResponse[]>      // cualquier rol
getPacientes({ force? }): Promise<PacienteResponse[]>             // solo personal
getMiPaciente(): Promise<PacienteResponse>                        // PACIENTE; 404 si no tiene ficha
getMiProfesional(usuarioId): Promise<ProfesionalResponse | null>  // no hay /profesional/me
getProfesional(id, signal?), getPaciente(id, signal?)             // sin caché, para fichas
searchProfesionales(nombre, tipo?, signal?)  // texto vacío → lista completa; tipo filtra en cliente
searchPacientes(nombre, signal?)             // texto vacío → lista completa
invalidateProfesionales(), invalidatePacientes(), invalidateDirectory()  // tras POST/PUT/DELETE
nombreDe(lista, id): string                  // nombre o «#id»
```

```tsx
const dir = useDirectory();
// { profesionales, pacientes, loading, error, reload, profesionalNombre(id), pacienteNombre(id), profesional(id), paciente(id) }
<td>{dir.profesionalNombre(cita.profesionalId)}</td>
const opciones = (dir.profesionales ?? []).map((p) => ({ value: String(p.id), label: p.nombre }));
```

Para un paciente, `dir.pacientes` contiene solo su ficha. Tras invalidar, `useDirectory` y la sesión se recargan solos.

### Fechas · `src/lib/dates.ts`

Hora de pared, sin zona. Nunca uses `new Date(str)`, `toISOString()` ni `toLocaleString()` con fechas del backend.

```ts
formatDateTime('2027-01-15T10:30:00')  // '15/01/2027 10:30'
formatDate(v) // '15/01/2027'   formatTime(v) // '10:30'
formatLongDate(v) // 'viernes, 15 de enero de 2027'   formatDayMonth(v) // '15 de enero'
toDateTimeInput(v) // '2027-01-15T10:30' para <DateTimeInput>
fromDateTimeInput('2027-01-15T10:30') // '2027-01-15T10:30:00' para el cuerpo; '' → null
toDateInput(v) / datePart(v) // '2027-01-15'
nowLocal() // LocalDateTime actual;  todayLocal() // 'yyyy-MM-dd'
isFuture(v, now?) ; compareLocalDateTime(a, b) ; normalizeLocalDateTime(v)
validateDayRange(desde, hasta) // null | 'Indica ambas fechas' | 'Hasta debe ser igual o posterior a Desde'
dayRangeQuery(desde, hasta)    // { desde: 'd T00:00:00', hasta: 'd T23:59:59' } o {}
inDayRange(v, desde, hasta)    // filtro local por día
minutesBetween(a, b) ; formatDuration(min) // '7 h 25 min' o '—'
```

### Formato y validación · `src/lib/format.ts`, `src/lib/validation.ts`

```ts
formatEuros(1234.5) // '1.234,50 €'
ESTADO_LABEL.EN_CURSO // 'En curso';  TIPO_LABEL.ENFERMERO // 'Enfermero/a';  ROL_LABEL.MEDICO // 'Médico'
collator.compare(a, b) ; includesText(nombre, filtro)

validateText(v, { required?, max?, min?, minMessage? }) // 'Completa este campo' | 'Máximo N caracteres' | undefined
validateSelect(v)      // 'Selecciona una opción' | undefined
validateOptionalId(v)  // 'Introduce un identificador entero' | undefined ;  parseOptionalId(v) // number | null
```

### Sesión · `useSession()`

```ts
const {
  status,        // 'restoring' | 'authenticated' | 'anonymous' (en tus páginas siempre 'authenticated')
  user, role, isStaff,          // user.id es la CUENTA, no el paciente ni el profesional
  profileStatus,                // 'idle' | 'loading' | 'ready' | 'missing' | 'error'
  paciente, pacienteId,         // ficha propia si role === 'PACIENTE'
  profesional, profesionalId,   // ficha propia si es personal (maxCoches, tipo…)
  displayName, logout, reloadProfile,
} = useSession();
```

Si tu pantalla edita la ficha propia (p. ej. un profesional se edita a sí mismo), llama a `invalidateProfesionales()` y el perfil se recalcula.

### Hooks

```ts
useAsync<T>(load: (signal) => Promise<T>, deps, { enabled? })
  // → { data, error, loading, initialLoading, reload, setData }
  // Conserva data mientras recarga y descarta respuestas antiguas. Pasa `signal` al cliente.
useDebouncedValue(value, 300)
useSort(rows, { clave: (row) => valor }, { key, dir })  // → { sorted, sort, toggle(key), setSort }
usePagination(items, resetKey, pageSize = 10)            // → { pageItems, page, setPage, total, pageSize, pages }
useFormErrors<Campos>()
  // → { formRef, fieldErrors, formError, errorFor(c), setLocal(errores) → ok, setField(c, msg),
  //     clearField(c), setFormError(msg), fromApiError(err, { messages?: {409: '…'}, fieldMap? }), clear }
useDocumentTitle(title)  // PageHeader ya lo hace
```

`fromApiError`: 400 con `fieldErrors` → bajo cada campo (y resumen si hay varios); el resto → aviso del formulario con `message`, o el texto de `messages[status]` si lo das (p. ej. el 409 genérico de un borrado). Enfoca el primer campo con error o el aviso. Pon `ref={form.formRef}` en el `<form>` o `formRef={form.formRef}` en `Modal`.

### Componentes · `src/components`

Todos aceptan `className`. Iconos: `<Icon name="plus|back|search|close|home|calendar|treatment|directory|profile|patients|payroll|car" />`.

| Componente | Props | Notas |
|---|---|---|
| `PageHeader` | `title, context?, actions?, back?: {to,label}, documentTitle?` | Único h1, título de pestaña, foco al navegar. `back` para detalles: `{ to: paths.pacientes, label: 'Pacientes' }` |
| `Card` | `title?, actions?, featured?, busy?, children` | `section.card.stack`; `featured` = bloque menta |
| `Button` | `variant?: 'secondary'\|'primary'\|'ghost'\|'danger'\|'link', type?, loading?, loadingText? = 'Guardando…', icon?, disabled?, onClick, ref?` | Botón real para acciones |
| `ButtonLink` | `to, variant?, icon?, children` | Enlace con aspecto de botón |
| `Badge` | `value, tone?: 'active'\|'paused'\|'info'\|'neutral'` | `value` admite `EN_CURSO`, `PARADO`, `FINALIZADO`, `MEDICO`, `ENFERMERO`, `DENTRO` (traduce y colorea) o texto libre con `tone` |
| `DataTable<T>` | `caption, columns: Column<T>[], rows, rowKey, sort?, onSort?, busy?` | `Column { key, label, render?, align?: 'right', sortable?, isAction? }`. Apila filas ≤ 1050 px. No pinta vacío |
| `Pagination` | `page, total, pageSize, onChange` | Oculta con una página |
| `FormField` | `label, id?, hint?, error?, required?, optional?, children` | Conecta id, `aria-invalid` y `aria-describedby` con el control hijo |
| `TextInput`, `Textarea` | `value, onChange(v: string), type?` + atributos nativos | |
| `Select` | `value, options: {value,label}[], onChange(v), placeholder?` | Valores string. Sin opciones: «No hay opciones disponibles» y desactivado |
| `DateTimeInput`, `DateInput` | `value, onChange(v), min?, max?` | Valores de input (`yyyy-MM-ddTHH:mm`, `yyyy-MM-dd`) |
| `SearchInput` | `value, onChange(v), onClear?` | Escape vacía. Usa `useDebouncedValue` |
| `FormAlert` | `message?, fieldErrors?, labels?` | Aviso `role=alert` dentro del formulario |
| `Modal` | `open, title, onClose, onSubmit?, actions?, busy?, initialFocusRef?, formRef?` | `dialog` nativo con `showModal()`, contiene el foco, Escape cierra (no si `busy`), devuelve el foco al origen o al h1 |
| `ConfirmDialog` | `open, title, description?, confirmLabel, cancelLabel? = 'Volver', onConfirm, onClose, busy?, busyLabel?, error?, tone? = 'danger', irreversible?` | Foco inicial en la acción segura. Con `tone='danger'` añade «Esta acción no se puede deshacer.» |
| `useToast()` | `.success(msg)`, `.error(msg)` | Éxito 4 s («Cita creada», «Cambios guardados»); errores persistentes |
| `EmptyState` | `title, description?, action?, as?: 'h2'\|'h3'\|'p'` | h3 por defecto (dentro de una Card con título) |
| `ErrorState` | `message? \| error?, onRetry?` | Aviso con «Reintentar» |
| `Skeleton` | `rows? = 3, label?` | Oculto a lectores con anuncio «Cargando…» |
| `FeaturePlaceholder`, `ForbiddenPage`, `NotFoundPage`, `AppShell`, `NavItem`, `Brand`, `AuthLayout` | | Uso interno de Base |

### Rutas · `src/routes.ts`

```ts
paths.paciente(5) // '/pacientes/5'
paths.pedirCita(3) // '/mis-citas?nueva=1&profesionalId=3'
paths.agendaDe(3), paths.tratamientosDe(3), paths.nominasDe(3)
tratamientoPaths(role).detail(id) // '/mis-tratamientos/8' (P) o '/tratamientos/8' (S)
nominaPaths(role).list            // '/nominas' (M) o '/mis-nominas' (E)
```

## Patrones obligatorios (resumen de diseno.md)

- Carga: `Skeleton` solo en `initialLoading`; al recargar conserva datos y marca `busy`. Fallo: `ErrorState` con `reload`.
- Detalle: 404 → «No se ha encontrado el registro» (`MSG_NOT_FOUND`) + enlace al listado. 403 por propiedad → `MSG_FORBIDDEN_RESOURCE`.
- Vacíos: sin filtros «Aún no hay …» con alta si se permite; con filtros «Sin resultados» + «Limpiar filtros».
- Escrituras: sin cambios optimistas, `loading` en el botón, tras éxito cerrar, invalidar directorio si toca, `reload()` de lo afectado y toast. En error, el diálogo sigue abierto.
- Ediciones: `GET` por id antes de abrir; PUT con **todos** los campos; nunca el id de la ruta en el cuerpo.
- DELETE: `ConfirmDialog` que nombra el registro y las consecuencias, verbo concreto. 409 genérico → `fromApiError(err, { messages: { 409: '…' } })` o `error` del ConfirmDialog.
- Búsqueda: 300 ms, recortar, `/buscar?nombre=` solo con texto. Filtrar y ordenar antes de paginar; volver a página 1 al filtrar (`usePagination(items, resetKey)`).
- Fechas al backend siempre con `fromDateTimeInput`/`dayRangeQuery`; filtros con `query` (URLSearchParams).

## Ejemplo: página de lista

```tsx
import { useState } from 'react';
import { Link } from 'react-router';
import { searchPacientes } from '../../api/directory';
import type { PacienteResponse } from '../../api/types';
import {
  Badge,
  Button,
  Card,
  DataTable,
  EmptyState,
  ErrorState,
  FormField,
  Icon,
  PageHeader,
  Pagination,
  SearchInput,
  Skeleton,
  type Column,
} from '../../components';
import { useAsync } from '../../hooks/useAsync';
import { useDebouncedValue } from '../../hooks/useDebouncedValue';
import { usePagination } from '../../hooks/usePagination';
import { useSort } from '../../hooks/useSort';
import { paths } from '../../routes';
import { PacienteDialog } from './PacienteDialog';

export function PacientesPage() {
  const [texto, setTexto] = useState('');
  const query = useDebouncedValue(texto.trim(), 300);
  const [alta, setAlta] = useState(false);

  const { data, error, initialLoading, loading, reload } = useAsync(
    (signal) => searchPacientes(query, signal),
    [query],
  );
  const { sorted, sort, toggle } = useSort(data ?? [], { nombre: (p) => p.nombre }, { key: 'nombre', dir: 'asc' });
  const { pageItems, page, setPage, total, pageSize } = usePagination(sorted, query);

  const columns: Column<PacienteResponse>[] = [
    { key: 'id', label: 'Ficha', render: (p) => `#${p.id}` },
    { key: 'nombre', label: 'Nombre', sortable: true, render: (p) => <Link to={paths.paciente(p.id)}>{p.nombre}</Link> },
    {
      key: 'cuenta',
      label: 'Cuenta',
      render: (p) => (p.usuarioId !== null ? <Badge value="Vinculada" tone="active" /> : <Badge value="Sin cuenta" />),
    },
    {
      key: 'acciones',
      label: 'Acciones',
      isAction: true,
      render: (p) => (
        <Link to={paths.paciente(p.id)} aria-label={`Ver ficha de ${p.nombre}`}>
          Ver ficha →
        </Link>
      ),
    },
  ];

  return (
    <>
      <PageHeader
        context="Área profesional"
        title="Pacientes"
        actions={
          <Button variant="primary" icon={<Icon name="plus" />} onClick={() => setAlta(true)}>
            Nuevo paciente
          </Button>
        }
      />
      <Card busy={loading}>
        <div className="toolbar">
          <FormField label="Buscar por nombre">
            <SearchInput value={texto} onChange={setTexto} />
          </FormField>
        </div>
        {initialLoading ? (
          <Skeleton rows={6} />
        ) : error ? (
          <ErrorState error={error} onRetry={reload} />
        ) : total === 0 ? (
          query ? (
            <EmptyState title="Sin resultados" action={<Button onClick={() => setTexto('')}>Limpiar filtros</Button>} />
          ) : (
            <EmptyState title="Aún no hay pacientes" action={<Button onClick={() => setAlta(true)}>Nuevo paciente</Button>} />
          )
        ) : (
          <>
            <h2 role="status">{total === 1 ? '1 paciente' : `${total} pacientes`}</h2>
            <DataTable
              caption="Pacientes"
              columns={columns}
              rows={pageItems}
              rowKey={(p) => p.id}
              sort={sort}
              onSort={(key) => toggle(key as 'nombre')}
              busy={loading}
            />
            <Pagination page={page} total={total} pageSize={pageSize} onChange={setPage} />
          </>
        )}
      </Card>
      <PacienteDialog open={alta} onClose={() => setAlta(false)} onSaved={() => { setAlta(false); reload(); }} />
    </>
  );
}
```

## Ejemplo: diálogo de formulario

```tsx
import { useEffect, useState } from 'react';
import { api } from '../../api/client';
import { invalidatePacientes } from '../../api/directory';
import type { PacienteRequest, PacienteResponse } from '../../api/types';
import { Button, FormAlert, FormField, Modal, TextInput, useToast } from '../../components';
import { useFormErrors } from '../../hooks/useFormErrors';
import { validateText } from '../../lib/validation';

type Field = 'nombre';

export interface PacienteDialogProps {
  open: boolean;
  /** Sin paciente: alta. Con paciente (cargado por GET /paciente/{id}): edición. */
  paciente?: PacienteResponse;
  onClose: () => void;
  onSaved: (paciente: PacienteResponse) => void;
}

export function PacienteDialog({ open, paciente, onClose, onSaved }: PacienteDialogProps) {
  const toast = useToast();
  const form = useFormErrors<Field>();
  const { clear } = form;
  const [nombre, setNombre] = useState('');
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    setNombre(paciente?.nombre ?? '');
    clear();
  }, [open, paciente, clear]);

  const validate = () => ({ nombre: validateText(nombre, { required: true, max: 150 }) });

  const submit = async () => {
    if (busy || !form.setLocal(validate())) return;
    setBusy(true);
    try {
      // PUT completo: se reenvía usuarioId para no desvincular la cuenta.
      const body: PacienteRequest = { nombre: nombre.trim(), usuarioId: paciente?.usuarioId ?? null };
      const saved = paciente
        ? await api.put<PacienteResponse>(`/paciente/${paciente.id}`, body)
        : await api.post<PacienteResponse>('/paciente', body);
      invalidatePacientes();
      toast.success(paciente ? 'Cambios guardados' : 'Paciente creado');
      onSaved(saved);
    } catch (error) {
      form.fromApiError(error);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal
      open={open}
      title={paciente ? 'Editar paciente' : 'Nuevo paciente'}
      onClose={onClose}
      onSubmit={submit}
      busy={busy}
      formRef={form.formRef}
      actions={
        <>
          <Button onClick={onClose} disabled={busy}>
            Volver
          </Button>
          <Button type="submit" variant="primary" loading={busy}>
            Guardar
          </Button>
        </>
      }
    >
      <FormAlert message={form.formError} fieldErrors={form.fieldErrors} labels={{ nombre: 'Nombre' }} />
      <FormField label="Nombre" required error={form.errorFor('nombre')} hint="Máximo 150 caracteres.">
        <TextInput
          value={nombre}
          onChange={(v) => {
            setNombre(v);
            form.clearField('nombre');
          }}
          onBlur={() => form.setField('nombre', validate().nombre)}
          maxLength={150}
        />
      </FormField>
    </Modal>
  );
}
```

Para un borrado:

```tsx
const [borrando, setBorrando] = useState<PacienteResponse | null>(null);
const [busy, setBusy] = useState(false);
const [error, setError] = useState<string | null>(null);

const eliminar = async () => {
  if (!borrando) return;
  setBusy(true);
  setError(null);
  try {
    await api.delete(`/paciente/${borrando.id}`);
    invalidatePacientes();
    toast.success('Paciente eliminado');
    setBorrando(null);
    navigate(paths.pacientes);
  } catch (err) {
    setError(isConflict(err)
      ? 'No se puede eliminar: el paciente tiene citas o tratamientos asociados. Elimínalos primero'
      : errorMessage(err));
  } finally {
    setBusy(false);
  }
};

<ConfirmDialog
  open={!!borrando}
  title={`¿Eliminar a ${borrando?.nombre}?`}
  description={<p>La cuenta vinculada no se elimina.</p>}
  confirmLabel="Eliminar paciente"
  busy={busy}
  busyLabel="Eliminando…"
  error={error}
  onConfirm={eliminar}
  onClose={() => { setBorrando(null); setError(null); }}
/>
```

## Pruebas

`src/test/setup.ts` carga jest-dom y limpia sessionStorage. Para páginas que usan `useSession`, envuelve con `<SessionContext.Provider value={…}>` (ver `src/auth/guards.test.tsx`) y usa `MemoryRouter`: el router de datos falla en jsdom por el AbortSignal de Node. Simula la red con `vi.stubGlobal('fetch', …)` (ver `src/api/client.test.ts`).
