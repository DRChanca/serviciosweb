# Requisitos del cliente web — Clínica + Parking

Documento de requisitos del frontend web. Lo leerán el diseñador (para diseñar la interfaz) y los implementadores (en paralelo). **Ninguno necesita leer el backend**: todo lo que el frontend necesita saber de la API está aquí.

Fuentes, en orden de autoridad: código de `solucion/clinica` (controladores, DTO, seguridad, servicios, manejador de errores), `solucion/api-gateway/.../application.properties`, `solucion/Garaje` (servicio de parking, solo para saber qué devuelve a través de clínica), `enunciado.pdf`, `propuesta_validada.txt` y `Diagramas/*.drawio`. Cada código de estado y cada regla de este documento sale del código.

---

## 0. Contexto, restricciones y despliegue

### 0.1 Lo que pide la asignatura (enunciado.pdf + propuesta validada)

- **Obligatorio**: «Debe desarrollarse al menos **un cliente web** que consuma los servicios». El enunciado añade que, como esa parte no se ha visto en la asignatura, «se puede aplicar los conocimientos aprendidos en asignaturas anteriores para realizar el cliente».
- **El enunciado no obliga a ninguna tecnología de frontend.** El stack se decidirá en la fase de diseño. Dos frases del enunciado influyen en esa decisión:
  - «La implementación debe ser preferiblemente realizada completamente en .Net, no obstante, si algún grupo quiere usar otro lenguaje en alguna parte concreta se permite Java o Python.»
  - «Una solución desarrollada íntegramente en .NET podrá alcanzar la máxima calificación. El uso de lenguajes, frameworks o protocolos adicionales deberá justificarse por su aportación al proyecto.»
  - El backend ya está en Java/Spring. Elegir un framework JS/TS para el frontend es posible, pero **hay que justificarlo en la memoria** (ver §9).
- «Los servicios deberán desplegarse en contenedores.»
- Se evalúa solo lo que aparece en el vídeo (máx. 20 min): el frontend tiene que permitir **demostrar los casos de uso y las situaciones de error** (ver §5 y §7).
- Hay que entregar las direcciones de acceso y los **datos de prueba** (usuarios de ejemplo para cada rol).
- Propuesta validada: los clientes registrados entran en la clínica, piden cita con sus médicos y siguen sus tratamientos. Dentro de la clínica se dan de alta clientes y profesionales y se gestionan sus nóminas. Los sanitarios gestionan sus permisos de aparcamiento (cambian de coche a menudo). Todo se hace «a través de una interfaz gráfica» que llama a la API REST.

### 0.2 Despliegue (decidido)

- Todo corre en **Docker Compose**. El contenedor `frontend` es **Nginx**: sirve la build estática y hace de proxy de `/api/` hacia `http://api-gateway:8080`.
- El navegador ve **un único origen**, así que no hay CORS. El frontend debe llamar a la API **siempre con URLs relativas**: `/api/v1/clinica/...`. Nunca se escriben en el código un host ni un puerto.
- En desarrollo, el proxy del dev-server reenvía `/api` a `http://localhost:8080`, donde escucha la gateway.
- La gateway recorta `/api/v1`: la ruta pública `/api/v1/clinica/x` llega a clínica como `/clinica/x`. **Consecuencia:** el campo `path` de los errores (§5) muestra la ruta interna `/clinica/...`, sin `/api/v1`.
- Como el frontend es una SPA servida por Nginx, todas las rutas de la SPA que no sean ficheros ni `/api/` deben devolver `index.html` (fallback de historial).
- Timeouts: la gateway corta a los 10 s de lectura (`GATEWAY_READ_TIMEOUT`). Clínica corta con parking a los 3 s de conexión y 5 s de lectura.

### 0.3 Qué API es pública

| Prefijo público | Destino | Auth | ¿La usa la web? |
|---|---|---|---|
| `/api/v1/clinica/**` | clinica-service | JWT Bearer (salvo `register` y `login`) | **Sí, es la única** |
| `POST /api/v1/parking/estancia`, `POST /api/v1/parking/estancia/sale`, `GET /api/v1/parking/estancia/dentro` | parking-service (Garaje) | Cabecera `X-API-Key` obligatoria (sin ella la gateway no enruta la petición) | **No** |

**Decisión: la web NO usa los endpoints de la barrera.** Son para el dispositivo de la barrera, se autentican con una API Key compartida, y **un navegador nunca debe tener esa clave** (quedaría expuesta en el bundle y en las herramientas de desarrollo). Además, la gateway borra `X-API-Key` en las peticiones a clínica. Toda la gestión de coches de la web va por `/api/v1/clinica/profesional/coche/**`, que es donde clínica aplica el límite de coches. Para enseñar entradas y salidas en el vídeo se usa curl/Postman o un script con la clave, fuera de la web (ver §9).

---

## 1. Alcance y actores

| Actor | Cómo se identifica | Qué puede hacer (según `@PreAuthorize` y las comprobaciones de propiedad) |
|---|---|---|
| **Visitante** (sin sesión) | — | Registrarse y hacer login. Nada más: cualquier otra llamada responde 401. |
| **PACIENTE** | JWT con `role=PACIENTE` | Ver su perfil de paciente (no puede editarlo). Ver profesionales (listar, buscar, detalle). **Pedir cita** (es el único rol que puede crearlas). Ver, modificar y cancelar **sus** citas. Ver **sus** tratamientos (con filtro por estado). No puede ver ni hacer nada con pacientes, nóminas o coches de otros. |
| **ENFERMERO** | JWT con `role=ENFERMERO` | CRUD completo de pacientes y profesionales (también de médicos). Ver todas las citas y las agendas por profesional; modificar y cancelar cualquier cita (**no puede crearlas**). CRUD de tratamientos. **Nóminas: solo ve las suyas** (lectura). Gestionar **sus** coches (alta y baja con cupo de 1, coches dentro, historial). |
| **MEDICO** | JWT con `role=MEDICO` | Todo lo que puede el ENFERMERO, y además **gestión completa de nóminas** (crear, ver todas, editar y borrar las de cualquier profesional). Cupo de coches: 2. |

«Personal» o «staff» significa en este documento MEDICO o ENFERMERO.

Notas de alcance:
- No hay administrador. Tampoco hay endpoints para listar usuarios (cuentas) ni para cambiar la contraseña, el rol o el username.
- Una **cuenta** (`usuario`: id, username, rol) y un **perfil** (`paciente` o `profesional`) son entidades distintas, cada una con su propio id. Se relacionan 1:1 a través de `usuarioId`. Al registrarse se crean las dos. El personal también puede crear perfiles sin cuenta.

---

## 2. Autenticación y sesión

### 2.1 Contratos

**`POST /api/v1/clinica/auth/register`** (público) → **201**

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `username` | string | sí | no vacío, ≤ 100. El backend lo recorta y lo pasa a minúsculas. |
| `password` | string | sí | entre 6 y 100 caracteres |
| `rol` | `"PACIENTE" \| "MEDICO" \| "ENFERMERO"` | sí | Un valor que no esté en la lista da 400 «Cuerpo de la petición mal formado…», **sin `fieldErrors`** |
| `nombre` | string | no | ≤ 150. Si falta o está en blanco, el perfil toma el `username` como nombre. |
| `numeroRegistro` | string | **solo para MEDICO** | ≤ 100. Obligatorio si `rol=MEDICO` y **prohibido** en los demás roles (400 sin `fieldErrors`). |

Efecto: en una sola transacción crea la cuenta y su perfil (Paciente, Médico o Enfermero) vinculados entre sí. Responde con un `AuthResponse`, así que **el usuario queda logueado nada más registrarse**.

Errores:
- 400 por validación (con `fieldErrors`).
- 400 si falta `numeroRegistro` siendo MEDICO, o si se envía con otro rol: mensajes «El número de registro es obligatorio para el rol MEDICO» y «El número de registro solo puede indicarse para el rol MEDICO», sin `fieldErrors`.
- 409 «Ya existe un usuario con ese username».
- 409 «Ya existe un médico con ese número de registro».

**`POST /api/v1/clinica/auth/login`** (público) → **200**

| Campo | Tipo | Oblig. |
|---|---|---|
| `username` | string | sí (no vacío). Da igual mayúsculas o minúsculas y los espacios de los extremos. |
| `password` | string | sí (no vacío) |

Errores: 400 por validación y **401 `"Credenciales inválidas"`**. Ese 401 sale tanto si el usuario no existe como si la contraseña es incorrecta.

**`AuthResponse`** (lo devuelven register y login):
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 3600,
  "user": { "id": 7, "username": "ana.lopez", "rol": "PACIENTE" }
}
```
- `expiresIn` va en **segundos**. Por defecto vale 3600 (1 h) y se configura con `JWT_EXPIRATION_MS`.
- `user.id` es el id de la **cuenta**, no el del paciente ni el del profesional (ver §6.6).

**`GET /api/v1/clinica/auth/me`** (cualquier usuario autenticado) → **200** `{ "id", "username", "rol" }`. Da 401 sin token o con un token inválido, y 404 «Usuario no encontrado» si la cuenta ya no existe.

### 2.2 El JWT

- HS256 y stateless: el backend no guarda sesiones.
- Claims: `iss` (`clinica-service`), `sub` (username), `uid` (id de cuenta, número), `role` (`PACIENTE`, `MEDICO` o `ENFERMERO`), `iat` y `exp`.
- **No hay refresh token ni endpoint de logout.** Cuando expira, hay que volver a hacer login.

### 2.3 Cómo lo usa el frontend

- Se envía en todas las peticiones protegidas: `Authorization: Bearer <accessToken>`.
- Se guarda **en memoria + `sessionStorage`** para que sobreviva a un F5 (recomendado; la decisión final está en §9). No se usan cookies: el backend no las lee.
- El rol y el id de cuenta se toman de `user` en la respuesta de login o register. Al recargar se piden de nuevo con `GET /auth/me`, o se decodifica el payload del JWT **solo para leerlo**, nunca para tomar decisiones de seguridad.
- La hora de caducidad se calcula con `expiresIn` (o con `exp`). Al llegar, se cierra la sesión sola y se lleva al usuario al login con el aviso «Tu sesión ha caducado».
- **Logout**: borrar el token y el estado de la aplicación y redirigir al login. Es solo del lado cliente: el token sigue siendo válido en el servidor hasta su `exp`.
- **401** en cualquier llamada que no sea login: cerrar la sesión, guardar la ruta actual y redirigir al login. Al volver a entrar, regresar a esa ruta.
- **403**: no cerrar la sesión. Mostrar «No tienes permiso para esta acción» en la propia pantalla o en una página 403. La navegación debe impedir llegar a esas pantallas (ver §3.0), pero el 403 se trata igual por si acaso.

### 2.4 Comportamiento del backend que afecta a la UX (se reporta tal cual)

- ⚠️ **El registro público deja elegir el rol.** Cualquiera puede registrarse como MEDICO, y con ello gestionar todas las nóminas, borrar pacientes, etc. El backend no lo impide. Es un fallo de seguridad que el estudiante debe decidir cómo tratar (§9). La UI puede, como mucho, esconder u ocultar parcialmente esa opción, **pero esconderla no protege nada**.
- Después de registrarse, el username aparece en minúsculas (`"Ana.Lopez"` se guarda como `"ana.lopez"`).

---

## 3. Requisitos funcionales

Formato: **RF-xx** — historia de usuario. *CA* = criterios de aceptación. *API* = endpoints que usa, con rutas relativas a `/api/v1/clinica`.

### 3.0 Transversales

**RF-01 Navegación por rol.** Como usuario, quiero ver solo las opciones de mi rol.
- CA: el menú y las rutas de la SPA dependen de `user.rol`. Si se entra por URL a una pantalla de otro rol, se redirige al inicio de ese rol.
- CA: el visitante solo ve Login y Registro.
- CA: el MEDICO ve el menú «Nóminas» con gestión completa. El ENFERMERO ve «Mis nóminas» (solo lectura).

**RF-02 Resolución de nombres.** Las respuestas de citas, tratamientos, nóminas y coches traen **solo ids** (`profesionalId`, `pacienteId`). La UI muestra nombres.
- CA (personal): se cargan `GET /profesional` y `GET /paciente` y los nombres se cruzan en el cliente, con caché mientras dure la sesión.
- CA (paciente): se cargan `GET /profesional` (los nombres de profesional) y `GET /paciente/me` (su propio nombre).
- CA: si un id no se encuentra, se muestra «#id».

### 3.1 Visitante

**RF-05 Registro.** Como visitante, quiero crear una cuenta para usar la clínica.
- CA: formulario con username, contraseña (con confirmación, que se comprueba solo en el cliente), nombre (opcional) y rol (salvo que se decida otra cosa en §9). Si el rol es MEDICO aparece «Número de registro» y es obligatorio. En los demás roles el campo se oculta y **no se envía**.
- CA: se valida en el cliente con las mismas reglas que el backend (§4.1). Los `fieldErrors` del 400 se muestran junto a su campo. Los 400 sin `fieldErrors` y los 409 se muestran como aviso del formulario.
- CA: si sale bien (201), se guarda la sesión y se entra en el inicio del rol.
- API: `POST /auth/register`.

**RF-03 Login.** Como usuario registrado, quiero iniciar sesión.
- CA: con 401 se muestra «Usuario o contraseña incorrectos» y no se dice cuál de los dos falla.
- CA: el botón se desactiva mientras la petición está en curso.
- CA: si sale bien, se redirige al inicio del rol (o a la ruta guardada, ver §2.3).
- API: `POST /auth/login`.

**RF-04 Logout y caducidad.** Como usuario, quiero cerrar sesión, y que la sesión se cierre sola al caducar.
- CA: lo descrito en §2.3. API: ninguna.

### 3.2 Paciente

**RF-10 Mi perfil.** Como paciente, quiero ver mis datos.
- CA: se muestran nombre, username y rol. Es de solo lectura: un paciente **no puede editar** su perfil, porque PUT `/paciente/{id}` es solo para el personal.
- CA: si da 404 (cuenta sin perfil de paciente vinculado), se muestra un mensaje explicativo («Tu cuenta no tiene ficha de paciente; contacta con la clínica») y las secciones de citas y tratamientos quedan desactivadas.
- API: `GET /paciente/me`, `GET /auth/me`.

**RF-11 Ver profesionales.** Como paciente, quiero consultar médicos y enfermeros para elegir con quién pedir cita.
- CA: listado con filtro Todos/Médicos/Enfermeros y búsqueda por nombre (contiene, sin distinguir mayúsculas). La búsqueda vacía no se envía.
- API: `GET /profesional`, `GET /profesional/medico`, `GET /profesional/enfermero`, `GET /profesional/buscar?nombre=`, `GET /profesional/{id}`.

**RF-12 Mis citas.** Como paciente, quiero ver mis citas.
- CA: lista ordenada por fecha ascendente (el backend ya la ordena), separando próximas y pasadas, con el nombre del profesional, la fecha y la hora.
- CA: si no hay citas se muestra un estado vacío con la acción «Pedir cita».
- API: `GET /cita`. Para un paciente devuelve solo sus citas. Alternativa: `GET /cita/paciente/{miPacienteId}`.

**RF-13 Pedir cita.** Como paciente, quiero reservar cita con un profesional en una fecha y hora.
- CA: se elige un profesional (de RF-11) y una fecha y hora. **El paciente no se envía**: lo saca el backend del JWT.
- CA: el cliente impide elegir fechas pasadas, porque el backend **no** lo valida (ver §6.9).
- CA: si sale bien (201), la cita aparece en «Mis citas». Un 404 «No existe el profesional…» se muestra como aviso.
- API: `POST /cita`.

**RF-14 Modificar cita.** Como paciente, quiero cambiar la fecha, la hora o el profesional de una cita mía.
- CA: el formulario viene relleno con el `profesionalId` y la `fecha` actuales, y **los dos se envían siempre** (son obligatorios, ver §6.1). No se envía `pacienteId`: para un paciente el backend lo ignora.
- CA: un 403 significa que la cita no es suya o no existe. Se muestra un aviso y se recarga la lista.
- API: `GET /cita/{id}`, `PUT /cita/{id}`.

**RF-15 Cancelar cita.** Como paciente, quiero cancelar una cita mía.
- CA: se pide confirmación porque es irreversible (la cita se borra). Con 204 desaparece de la lista.
- API: `DELETE /cita/{id}`.

**RF-16 Mis tratamientos.** Como paciente, quiero seguir mis tratamientos.
- CA: lista con nombre, profesional y estado (insignia por estado: EN_CURSO, PARADO, FINALIZADO), con un filtro por estado. Es de solo lectura.
- API: `GET /tratamiento[?estado=]` (para un paciente devuelve solo los suyos), `GET /tratamiento/{id}`. Alternativa: `GET /tratamiento/paciente/{miPacienteId}[?estado=]`.

### 3.3 Personal (MEDICO y ENFERMERO)

**RF-20 Identificar mi perfil profesional.** Como profesional, la app necesita saber mi `profesionalId` (para la agenda por defecto, la ficha, etc.).
- CA: tras el login, se cargan `GET /profesional` y se busca el profesional cuyo `usuarioId === user.id`. Si no hay ninguno (cuenta sin perfil), se avisa de que «Mis coches» y «Mis nóminas» no estarán disponibles (esos endpoints darán 404). Ver §6.6.
- API: `GET /profesional`.

**RF-21 Listado y búsqueda de pacientes.**
- CA: tabla con id, nombre y una indicación de si tiene cuenta (`usuarioId` distinto de null). Búsqueda por nombre (contiene, sin distinguir mayúsculas). Con el texto vacío se usa el listado completo, porque `buscar` con el nombre vacío da 400.
- CA: no hay paginación en la API. La paginación y la ordenación se hacen en el cliente.
- API: `GET /paciente`, `GET /paciente/buscar?nombre=`.

**RF-22 Alta de paciente.**
- CA: campos nombre (obligatorio, ≤ 150) y «Id de cuenta a vincular» (opcional, avanzado).
- CA: errores posibles: 404 si la cuenta no existe, 400 si la cuenta no tiene rol PACIENTE, 409 si ya está vinculada a otro paciente.
- API: `POST /paciente`.

**RF-23 Ficha y edición de paciente.**
- CA: la ficha muestra los datos del paciente, sus citas y sus tratamientos.
- CA: la edición **reenvía el `usuarioId` actual** si el usuario no lo cambia, porque omitirlo **desvincula la cuenta** (§6.2). Desvincular conscientemente necesita una acción explícita con confirmación.
- API: `GET /paciente/{id}`, `PUT /paciente/{id}`, `GET /cita/paciente/{id}`, `GET /tratamiento/paciente/{id}[?estado=]`.

**RF-24 Baja de paciente.**
- CA: se pide confirmación. Un 409 «El recurso entra en conflicto con uno existente» significa que el paciente tiene citas o tratamientos. Se muestra «No se puede eliminar: el paciente tiene citas o tratamientos asociados. Elimínalos primero».
- API: `DELETE /paciente/{id}`.

**RF-25 Listado, búsqueda y ficha de profesionales.**
- CA: tabla con tipo (MEDICO/ENFERMERO), nombre, nº de registro (solo médicos), cupo de coches (`maxCoches`) y si tiene cuenta. Filtro por tipo y búsqueda por nombre.
- CA: la ficha muestra los datos y enlaces a su agenda (RF-30) y a sus tratamientos (RF-33). Para un MEDICO, también a sus nóminas (RF-40).
- API: `GET /profesional`, `/profesional/medico`, `/profesional/enfermero`, `/profesional/buscar?nombre=`, `/profesional/{id}`.

**RF-26 Alta de profesional.**
- CA: primero se elige el tipo.
  - Médico: nombre (obligatorio), nº de registro (obligatorio) y id de cuenta (opcional, con rol MEDICO).
  - Enfermero: nombre e id de cuenta (opcional, con rol ENFERMERO).
- CA: errores: 409 si el nº de registro está duplicado o la cuenta ya está vinculada, 400 si el rol de la cuenta no encaja, 404 si la cuenta no existe.
- API: `POST /profesional/medico`, `POST /profesional/enfermero`.

**RF-27 Edición de profesional.**
- CA: el **tipo no se puede cambiar**. En un médico, el nº de registro es obligatorio. En un enfermero, el campo no se muestra y no se envía (si va con texto, da 400).
- CA: se **reenvía el `usuarioId` actual** (§6.2). Si se desvincula la cuenta de un profesional, ese profesional pierde «Mis coches» y «Mis nóminas», así que se avisa en la confirmación.
- API: `PUT /profesional/{id}`.

**RF-28 Baja de profesional.**
- CA: se pide confirmación. Un 409 genérico significa que tiene citas, tratamientos o nóminas asociadas. Se muestra un mensaje equivalente al de RF-24.
- CA: el aviso de confirmación dice que sus matrículas del parking **no se borran** (§6.12).
- API: `DELETE /profesional/{id}`.

**RF-30 Agenda de citas.** Como profesional, quiero ver la agenda de un profesional (la mía por defecto) en un rango de fechas.
- CA: selector de profesional (por defecto el mío, RF-20) y rango desde/hasta. Vista de lista y, si da tiempo, de calendario semanal.
- CA: **se envían los dos extremos o ninguno**. El cliente no deja hacer una búsqueda con solo uno, ni con `hasta < desde`, porque el backend responde 400.
- CA: vista adicional «Todas las citas» con `GET /cita`. **No viene ordenada**: se ordena en el cliente por fecha.
- API: `GET /cita/profesional/{profesionalId}[?desde=&hasta=]`, `GET /cita`, `GET /cita/{id}`.

**RF-31 Modificar o reprogramar una cita.**
- CA: formulario con profesional, paciente y fecha. **Los tres son obligatorios** para el personal (`pacienteId` también; si falta, 400 «El pacienteId es obligatorio»). Viene relleno con los valores actuales.
- CA: el personal **no puede crear citas**. La UI no ofrece «Nueva cita» al personal (§6.4).
- API: `PUT /cita/{id}`.

**RF-32 Cancelar una cita.**
- CA: se pide confirmación. Con 204 desaparece de la lista.
- API: `DELETE /cita/{id}`.

**RF-33 Listado de tratamientos.**
- CA: tabla con nombre, paciente, profesional y estado, con filtro por estado. Hay vistas por paciente (desde su ficha) y por profesional («Mis tratamientos» = el mío).
- API: `GET /tratamiento[?estado=]`, `GET /tratamiento/paciente/{id}[?estado=]`, `GET /tratamiento/profesional/{id}`, `GET /tratamiento/{id}`.

**RF-34 Alta de tratamiento.**
- CA: campos nombre (obligatorio, ≤ 150), paciente (selector con búsqueda, obligatorio) y estado inicial (opcional; si no se indica, `EN_CURSO`).
- CA: el profesional es siempre el autenticado y **no se envía**. Si mi cuenta no tiene perfil profesional, la respuesta es 404.
- API: `POST /tratamiento`.

**RF-35 Editar tratamiento y cambiar su estado.**
- CA: edición completa (nombre, paciente, estado y profesional). Además hay una acción rápida «Cambiar estado» que, por debajo, envía el **PUT completo** con los valores actuales y el nuevo estado.
- CA: **se envía siempre el `profesionalId` actual**. Si se omite, el tratamiento se reasigna al usuario que edita (§6.3).
- CA: el backend permite cualquier cambio de estado. No hay transiciones prohibidas.
- API: `PUT /tratamiento/{id}`.

**RF-36 Borrar tratamiento.**
- CA: se pide confirmación. Con 204 desaparece de la lista.
- API: `DELETE /tratamiento/{id}`.

**RF-40 Gestión de nóminas (solo MEDICO).**
- CA: listado de todas las nóminas con profesional e importe mensual (formato `1.234,56 €`), con filtro por profesional.
- CA: crear y editar con importe (≥ 0, como mucho 2 decimales, ver §6.10) y profesional (selector, obligatorio). El PUT es completo.
- CA: borrar con confirmación.
- API: `GET /nomina`, `GET /nomina/{id}`, `GET /nomina/profesional/{id}`, `POST /nomina`, `PUT /nomina/{id}`, `DELETE /nomina/{id}`.

**RF-41 Mis nóminas (ENFERMERO).**
- CA: listado de solo lectura con mis nóminas. Si da 404, mi cuenta no tiene perfil profesional y se muestra un mensaje explicativo.
- API: `GET /nomina`. Para un ENFERMERO devuelve solo las suyas. Alternativa: `GET /nomina/profesional/{miId}`.

**RF-50 Mis coches.** Como profesional, quiero ver las matrículas que tengo autorizadas en el parking.
- CA: lista de matrículas y un indicador de cupo «n / maxCoches» (`maxCoches` sale de mi `ProfesionalResponse`: 2 para un médico, 1 para un enfermero). Cuando se alcanza el cupo, el botón «Añadir» se desactiva y se explica por qué.
- API: `GET /profesional/coche`, `GET /profesional` (para el cupo, RF-20).

**RF-51 Registrar un coche.**
- CA: campo matrícula (obligatorio, ≤ 20). Se muestra cómo la guardará el backend (sin espacios en los extremos y en mayúsculas).
- CA: errores 409, que se distinguen por `message`: cupo alcanzado («…ya tiene el máximo de coches permitido (N)») o matrícula ya registrada, por mí o por otro («La matrícula X ya está registrada»).
- CA: el 502 se trata según §5.
- API: `POST /profesional/coche`.

**RF-52 Dar de baja un coche.**
- CA: se pide confirmación, avisando de que la matrícula **dejará de aparecer en el historial** (§6.11).
- CA: la matrícula va en la ruta **codificada con `encodeURIComponent`**. Un 404 significa que no es mía.
- API: `DELETE /profesional/coche/{matricula}`.

**RF-53 Coches dentro del parking ahora.**
- CA: lista de estancias abiertas con matrícula y hora de llegada. Botón «Actualizar». Si no hay ninguna: «Ninguno de tus coches está dentro ahora».
- API: `GET /profesional/coche/dentro`.

**RF-54 Historial del parking.**
- CA: tabla con matrícula, llegada, salida («Dentro» si es `null`) y duración calculada. El backend la ordena por llegada descendente. Filtros por matrícula y por rango de fechas, aplicados en el cliente.
- API: `GET /profesional/coche/historial`.

**RF-60 Inicio del personal.** Panel con accesos rápidos y un resumen: mis citas de hoy (RF-30 con el rango del día) y el estado de mis coches (RF-53). El resumen de coches no debe romper el panel si parking falla (502): esa tarjeta muestra el error y el resto del panel funciona.

**RF-61 Inicio del paciente.** Resumen con la próxima cita (de RF-12) y los tratamientos en curso (RF-16 con `estado=EN_CURSO`), con accesos a pedir cita, mis citas y mis tratamientos.

### 3.4 Pantallas

| Rol | Pantallas |
|---|---|
| Visitante | Login · Registro |
| Paciente | Inicio · Mi perfil · Profesionales (lista y detalle) · Mis citas (lista + pedir + modificar + cancelar) · Mis tratamientos (lista + detalle) |
| MEDICO / ENFERMERO | Inicio · Pacientes (lista/búsqueda, alta, ficha con citas y tratamientos, edición) · Profesionales (lista/búsqueda, alta médico/enfermero, ficha, edición) · Agenda (por profesional y rango + todas las citas; modificar y cancelar) · Tratamientos (lista/filtro, alta, edición/cambio de estado) · Mis coches (matrículas + cupo, alta/baja, dentro ahora, historial) |
| solo MEDICO | Nóminas (lista, alta, edición, borrado) |
| solo ENFERMERO | Mis nóminas (lectura) |
| Todos | Página 403 · Página 404 de la SPA · Aviso de sesión caducada |

---

## 4. Contrato de API

Base pública: **`/api/v1/clinica`**. Todas las rutas de abajo son relativas a ella. Todos los cuerpos son JSON (`Content-Type: application/json`). Todos los endpoints salvo `register` y `login` necesitan `Authorization: Bearer <token>`. Sin token, o con uno inválido o caducado, la respuesta es **401**.

### 4.0 Convenciones y formatos

- **Ids**: enteros (`Long`). En JSON van como número.
- **Fechas y horas** (`Cita.fecha`, `horaLlegada`, `horaSalida`): `LocalDateTime` **sin zona horaria**, en ISO-8601 `yyyy-MM-ddTHH:mm:ss`. Ejemplo: `"2027-01-15T10:30:00"`.
  - Envío (cuerpo JSON): mandar exactamente `yyyy-MM-ddTHH:mm:ss`, **sin `Z` ni offset**. El backend también acepta `yyyy-MM-ddTHH:mm`.
  - Envío (query `desde`/`hasta`): el mismo formato, codificado en la URL.
  - Recepción: el backend serializa con el formato ISO local. Los segundos aparecen siempre y las fracciones de segundo solo si las hay (posible en `horaLlegada`/`horaSalida`, que pone el servidor con `now()`). El parser del cliente debe aceptar `yyyy-MM-ddTHH:mm[:ss[.fffffffff]]`.
  - ⚠️ **No usar `Date.toISOString()`**, porque convierte a UTC y desplaza la hora. Tratar el valor como «hora de pared» de la clínica (ver §6.13).
- **Timestamps de error** (`ApiError.timestamp`): `Instant` ISO en UTC con `Z`. Ejemplo: `"2026-12-14T09:12:33.481Z"`.
- **Importes** (`dineroAlMes`): número JSON decimal (`BigDecimal`). Ejemplo: `1850.50`.
- **Enums**: van como cadena, en mayúsculas exactas.
  - `Rol`: `PACIENTE`, `MEDICO`, `ENFERMERO`.
  - `EstadoTratamiento`: `EN_CURSO`, `PARADO`, `FINALIZADO`.
  - `ProfesionalResponse.tipo`: `"MEDICO"` o `"ENFERMERO"`.
- **Listas**: array JSON. **Sin paginación**: devuelven el conjunto completo. Si no hay resultados, devuelven `[]` (nunca 404).
- **PUT = sustitución completa** del recurso (§6.1).
- **DELETE correcto** = 204 sin cuerpo. **POST correcto** = 201 con el recurso creado.
- Errores comunes a todos los endpoints protegidos: **401** (sin token, token inválido o caducado) y **403** (el rol no tiene permiso o el recurso no es suyo). Las tablas de abajo solo añaden los errores propios de cada endpoint.
- Errores comunes por formato:
  - 400 «Cuerpo de la petición mal formado o con valores no válidos»: JSON inválido, un tipo incorrecto o un enum desconocido.
  - 400 «Parámetro 'x' con formato o valor no válido»: un id o query param que no se puede convertir.
  - 400 «Falta el parámetro obligatorio 'x'».
  - 405 por un método no soportado.

**Por qué el 403 a veces sustituye al 404.** En los endpoints con comprobación de propiedad (marcados como «**propio**»), si un PACIENTE (o un ENFERMERO, en el caso de las nóminas) pide un recurso **que no existe o que no es suyo**, recibe **403**, no 404. El backend lo hace a propósito para no revelar qué ids existen.

### 4.1 Auth — `/auth`

| Método | Ruta | Roles | Cuerpo | Respuesta | Éxito | Errores |
|---|---|---|---|---|---|---|
| POST | `/auth/register` | público | `RegisterRequest` | `AuthResponse` | 201 | 400 (validación; `numeroRegistro` según el rol), 409 (username o nº de registro duplicado) |
| POST | `/auth/login` | público | `LoginRequest` | `AuthResponse` | 200 | 400 (validación), 401 «Credenciales inválidas» |
| GET | `/auth/me` | autenticado | — | `UserProfileResponse` | 200 | 401, 404 (la cuenta ya no existe) |

Los esquemas están en §2.1. `UserProfileResponse` = `{ id: number, username: string, rol: Rol }`.

Ejemplo:
```http
POST /api/v1/clinica/auth/register
{ "username": "dr.garcia", "password": "secreto1", "rol": "MEDICO", "nombre": "Luis García", "numeroRegistro": "COL-28-12345" }
→ 201
{ "accessToken": "eyJ...", "tokenType": "Bearer", "expiresIn": 3600,
  "user": { "id": 3, "username": "dr.garcia", "rol": "MEDICO" } }
```

### 4.2 Pacientes — `/paciente`

`PacienteRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 (el backend lo recorta) |
| `usuarioId` | number \| null | no | Si va, la cuenta debe existir (si no, 404), tener rol PACIENTE (si no, 400) y no estar vinculada a otro paciente (si no, 409). **Si se omite o es `null` en un PUT, desvincula la cuenta.** |

`PacienteResponse` = `{ id: number, nombre: string, usuarioId: number | null }`

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/paciente` | MEDICO, ENFERMERO | — | `PacienteRequest` → `PacienteResponse` | 201 | 400, 404 (cuenta), 409 (cuenta ya vinculada) |
| GET | `/paciente` | MEDICO, ENFERMERO | — | → `PacienteResponse[]` | 200 | — |
| GET | `/paciente/me` | PACIENTE | — | → `PacienteResponse` | 200 | 404 (la cuenta no tiene paciente vinculado) |
| GET | `/paciente/buscar` | MEDICO, ENFERMERO | query `nombre` (oblig., no vacío; «contiene», sin distinguir mayúsculas) | → `PacienteResponse[]` | 200 | 400 (falta `nombre` o está en blanco) |
| GET | `/paciente/{id}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `id` | → `PacienteResponse` | 200 | 404 (staff, no existe), 403 (paciente: no es él o no existe) |
| PUT | `/paciente/{id}` | MEDICO, ENFERMERO | path `id` | `PacienteRequest` → `PacienteResponse` | 200 | 400, 404 (paciente o cuenta), 409 |
| DELETE | `/paciente/{id}` | MEDICO, ENFERMERO | path `id` | — | 204 | 404, **409 genérico** (tiene citas o tratamientos) |

Ejemplo:
```http
PUT /api/v1/clinica/paciente/5
{ "nombre": "Ana López Pérez", "usuarioId": 7 }
→ 200 { "id": 5, "nombre": "Ana López Pérez", "usuarioId": 7 }
```

### 4.3 Profesionales — `/profesional`

`CreateMedicoRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 |
| `numeroRegistro` | string | sí | no vacío, ≤ 100, único (si no, 409) |
| `usuarioId` | number \| null | no | La cuenta debe tener rol **MEDICO** (si no, 400), existir (si no, 404) y no estar vinculada a otro profesional (si no, 409) |

`CreateEnfermeroRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 |
| `usuarioId` | number \| null | no | Igual que en `CreateMedicoRequest`, pero el rol debe ser **ENFERMERO** |

`UpdateProfesionalRequest` (sirve para los dos tipos):

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 |
| `numeroRegistro` | string \| null | **sí si es médico** | ≤ 100. En un médico, si falta o está en blanco, 400 «El número de registro es obligatorio» (sin `fieldErrors`). En un enfermero, si va con texto, 400 «Un enfermero no puede tener número de registro». Si está duplicado, 409. |
| `usuarioId` | number \| null | no | Las mismas reglas de rol y vínculo. **Si se omite o es `null`, desvincula la cuenta.** |

`ProfesionalResponse`:

| Campo | Tipo | Nota |
|---|---|---|
| `id` | number | id del profesional |
| `tipo` | `"MEDICO"` \| `"ENFERMERO"` | |
| `nombre` | string | |
| `numeroRegistro` | string \| null | `null` en los enfermeros |
| `maxCoches` | number | 2 en los médicos y 1 en los enfermeros |
| `usuarioId` | number \| null | id de la cuenta vinculada |

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/profesional/medico` | MEDICO, ENFERMERO | — | `CreateMedicoRequest` → `ProfesionalResponse` | 201 | 400, 404 (cuenta), 409 (nº de registro o cuenta ya vinculada) |
| POST | `/profesional/enfermero` | MEDICO, ENFERMERO | — | `CreateEnfermeroRequest` → `ProfesionalResponse` | 201 | 400, 404, 409 |
| GET | `/profesional` | autenticado | — | → `ProfesionalResponse[]` | 200 | — |
| GET | `/profesional/medico` | autenticado | — | → `ProfesionalResponse[]` | 200 | — |
| GET | `/profesional/enfermero` | autenticado | — | → `ProfesionalResponse[]` | 200 | — |
| GET | `/profesional/buscar` | autenticado | query `nombre` (oblig., no vacío; «contiene», sin distinguir mayúsculas) | → `ProfesionalResponse[]` | 200 | 400 |
| GET | `/profesional/{id}` | autenticado | path `id` | → `ProfesionalResponse` | 200 | 404 |
| PUT | `/profesional/{id}` | MEDICO, ENFERMERO | path `id` | `UpdateProfesionalRequest` → `ProfesionalResponse` | 200 | 400, 404, 409 |
| DELETE | `/profesional/{id}` | MEDICO, ENFERMERO | path `id` | — | 204 | 404, **409 genérico** (tiene citas, tratamientos o nóminas) |

Ejemplo:
```http
POST /api/v1/clinica/profesional/enfermero
{ "nombre": "Marta Díaz", "usuarioId": null }
→ 201 { "id": 4, "tipo": "ENFERMERO", "nombre": "Marta Díaz", "numeroRegistro": null, "maxCoches": 1, "usuarioId": null }
```

### 4.4 Coches del profesional autenticado — `/profesional/coche`

El profesional **siempre se saca del JWT, nunca de la URL**. Todos estos endpoints dan **404 «No existe un perfil de profesional asociado al usuario autenticado»** si la cuenta no tiene perfil profesional. Todos llaman por debajo al servicio de parking (ver §5.3: 502).

`AddCocheRequest` = `{ matricula: string }`. Es obligatoria y no puede estar vacía (≤ 20). El backend la recorta y la pasa a mayúsculas.

`MatriculaParkingResponse` = `{ id: number, matricula: string, profesionalId: number }`. El `id` es interno del parking y la UI no lo necesita.

`EstanciaParkingResponse` = `{ id: number, matricula: string, horaLlegada: LocalDateTime, horaSalida: LocalDateTime | null }`. `horaSalida` es `null` mientras el coche sigue dentro.

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/profesional/coche` | MEDICO, ENFERMERO | — | `AddCocheRequest` → `MatriculaParkingResponse` | 201 | 400, 404 (sin perfil), **409** (cupo alcanzado: «El profesional con id N ya tiene el máximo de coches permitido (M)»; matrícula ya registrada: «La matrícula X ya está registrada»), 502 |
| GET | `/profesional/coche` | MEDICO, ENFERMERO | — | → `MatriculaParkingResponse[]` | 200 | 404, 502 |
| DELETE | `/profesional/coche/{matricula}` | MEDICO, ENFERMERO | path `matricula` (codificada en la URL; no distingue mayúsculas ni espacios en los extremos) | — | 204 | 404 (sin perfil, o «El profesional con id N no tiene registrada la matrícula X»), 502 |
| GET | `/profesional/coche/dentro` | MEDICO, ENFERMERO | — | → `EstanciaParkingResponse[]`, por llegada ascendente | 200 | 404, 502 |
| GET | `/profesional/coche/historial` | MEDICO, ENFERMERO | — | → `EstanciaParkingResponse[]`, por llegada **descendente**, incluidas las abiertas | 200 | 404, 502 |

Ejemplo:
```http
POST /api/v1/clinica/profesional/coche
{ "matricula": " 1234abc " }
→ 201 { "id": 9, "matricula": "1234ABC", "profesionalId": 3 }

GET /api/v1/clinica/profesional/coche/historial
→ 200 [
  { "id": 21, "matricula": "1234ABC", "horaLlegada": "2026-12-14T08:02:11.532", "horaSalida": null },
  { "id": 17, "matricula": "1234ABC", "horaLlegada": "2026-12-13T08:05:40", "horaSalida": "2026-12-13T15:31:02" }
]
```

### 4.5 Citas — `/cita`

`CreateCitaRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `profesionalId` | number | sí | Si el profesional no existe, 404 |
| `fecha` | LocalDateTime | sí | Formato del §4.0. **Sin validación de futuro ni de solapes.** |

`pacienteId` no se envía: se saca del JWT.

`UpdateCitaRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `profesionalId` | number | sí | 404 si no existe |
| `pacienteId` | number \| null | **sí para el personal**. Para un PACIENTE se ignora. | Si falta siendo personal, 400 «El pacienteId es obligatorio». Si no existe, 404. |
| `fecha` | LocalDateTime | sí | |

`CitaResponse` = `{ id: number, profesionalId: number, pacienteId: number, fecha: LocalDateTime }`

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/cita` | **solo PACIENTE** | — | `CreateCitaRequest` → `CitaResponse` | 201 | 400, 404 (el profesional no existe, o la cuenta no tiene paciente vinculado) |
| GET | `/cita` | autenticado | — | → `CitaResponse[]`. **PACIENTE: solo las suyas, por fecha ascendente. Personal: todas, sin orden.** | 200 | 404 (paciente sin perfil) |
| GET | `/cita/{id}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `id` | → `CitaResponse` | 200 | 404 (personal), 403 (paciente) |
| GET | `/cita/paciente/{pacienteId}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `pacienteId` | → `CitaResponse[]`, por fecha ascendente | 200 | 403 |
| GET | `/cita/profesional/{profesionalId}` | MEDICO, ENFERMERO | path `profesionalId`; query `desde`, `hasta` (LocalDateTime, **los dos o ninguno**, ambos incluidos) | → `CitaResponse[]`, por fecha ascendente | 200 | 400 («Los parámetros 'desde' y 'hasta' deben indicarse juntos», «La fecha 'hasta' no puede ser anterior a 'desde'», formato) |
| PUT | `/cita/{id}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `id` | `UpdateCitaRequest` → `CitaResponse` | 200 | 400, 404 (cita, profesional o paciente), 403 |
| DELETE | `/cita/{id}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `id` | — | 204 | 404 (personal), 403 (paciente) |

`GET /cita/profesional/{id}` con un id que no existe devuelve `[]`, no 404.

Ejemplos:
```http
POST /api/v1/clinica/cita          (token de PACIENTE)
{ "profesionalId": 3, "fecha": "2027-01-15T10:30:00" }
→ 201 { "id": 12, "profesionalId": 3, "pacienteId": 5, "fecha": "2027-01-15T10:30:00" }

GET /api/v1/clinica/cita/profesional/3?desde=2027-01-15T00:00:00&hasta=2027-01-15T23:59:59
→ 200 [ { "id": 12, "profesionalId": 3, "pacienteId": 5, "fecha": "2027-01-15T10:30:00" } ]
```

### 4.6 Tratamientos — `/tratamiento`

`CreateTratamientoRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 |
| `pacienteId` | number | sí | 404 si no existe |
| `estado` | EstadoTratamiento \| null | no | Por defecto `EN_CURSO` |

El profesional se saca del JWT.

`UpdateTratamientoRequest`:

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `nombre` | string | sí | no vacío, ≤ 150 |
| `profesionalId` | number \| null | no | **Si se omite, el tratamiento pasa al profesional autenticado.** 404 si no existe. |
| `pacienteId` | number | sí | 404 si no existe |
| `estado` | EstadoTratamiento | sí | |

`TratamientoResponse` = `{ id: number, nombre: string, profesionalId: number, pacienteId: number, estado: EstadoTratamiento }`

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/tratamiento` | MEDICO, ENFERMERO | — | `CreateTratamientoRequest` → `TratamientoResponse` | 201 | 400, 404 (paciente, o la cuenta no tiene perfil profesional) |
| GET | `/tratamiento` | autenticado | query `estado` (opcional) | → `TratamientoResponse[]`. **PACIENTE: solo los suyos. Personal: todos.** | 200 | 400 (estado inválido), 404 (paciente sin perfil) |
| GET | `/tratamiento/{id}` | MEDICO, ENFERMERO, PACIENTE **propio** | path `id` | → `TratamientoResponse` | 200 | 404 (personal), 403 (paciente) |
| GET | `/tratamiento/paciente/{pacienteId}` | MEDICO, ENFERMERO, PACIENTE **propio** | path; query `estado` (opcional) | → `TratamientoResponse[]` | 200 | 400, 403 |
| GET | `/tratamiento/profesional/{profesionalId}` | MEDICO, ENFERMERO | path | → `TratamientoResponse[]` | 200 | — |
| PUT | `/tratamiento/{id}` | MEDICO, ENFERMERO | path `id` | `UpdateTratamientoRequest` → `TratamientoResponse` | 200 | 400, 404 |
| DELETE | `/tratamiento/{id}` | MEDICO, ENFERMERO | path `id` | — | 204 | 404 |

Ejemplo:
```http
PUT /api/v1/clinica/tratamiento/8
{ "nombre": "Rehabilitación rodilla", "profesionalId": 3, "pacienteId": 5, "estado": "PARADO" }
→ 200 { "id": 8, "nombre": "Rehabilitación rodilla", "profesionalId": 3, "pacienteId": 5, "estado": "PARADO" }
```

### 4.7 Nóminas — `/nomina`

`NominaRequest` (alta y edición):

| Campo | Tipo | Oblig. | Validación |
|---|---|---|---|
| `dineroAlMes` | number | sí | ≥ 0. En base de datos es `numeric(10,2)`: limitar en la UI a 2 decimales y < 100 000 000. |
| `profesionalId` | number | sí | 404 si no existe |

`NominaResponse` = `{ id: number, dineroAlMes: number, profesionalId: number }`

| Método | Ruta | Roles | Parámetros | Cuerpo → Respuesta | Éxito | Errores específicos |
|---|---|---|---|---|---|---|
| POST | `/nomina` | **MEDICO** | — | `NominaRequest` → `NominaResponse` | 201 | 400, 404 |
| GET | `/nomina` | MEDICO, ENFERMERO | — | → `NominaResponse[]`. **MEDICO: todas. ENFERMERO: solo las suyas.** | 200 | 404 (enfermero sin perfil) |
| GET | `/nomina/{id}` | MEDICO, ENFERMERO **propio** | path `id` | → `NominaResponse` | 200 | 404 (médico), 403 (enfermero) |
| GET | `/nomina/profesional/{profesionalId}` | MEDICO, ENFERMERO **propio** | path | → `NominaResponse[]` | 200 | 403 |
| PUT | `/nomina/{id}` | **MEDICO** | path `id` | `NominaRequest` → `NominaResponse` | 200 | 400, 404 |
| DELETE | `/nomina/{id}` | **MEDICO** | path `id` | — | 204 | 404 |

El PACIENTE recibe 403 en todos los endpoints de nóminas.

Ejemplo:
```http
POST /api/v1/clinica/nomina
{ "dineroAlMes": 2450.00, "profesionalId": 4 }
→ 201 { "id": 2, "dineroAlMes": 2450.00, "profesionalId": 4 }
```

### 4.8 Recuento

- **44 endpoints de clínica** que usa la web: auth 3, paciente 7, profesional 9, coche 5, cita 7, tratamiento 7, nómina 6.
- **3 endpoints de la barrera** del parking, públicos pero **no usados por la web**.

---

## 5. Formato de errores y presentación en la UI

### 5.1 `ApiError` (todos los errores de clínica)

```json
{
  "timestamp": "2026-12-14T09:12:33.481Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Error de validación en la petición",
  "path": "/clinica/auth/register",
  "fieldErrors": { "password": "La contraseña debe tener entre 6 y 100 caracteres" }
}
```

| Campo | Tipo | Nota |
|---|---|---|
| `timestamp` | string ISO (UTC, `Z`) | |
| `status` | number | |
| `error` | string | Frase HTTP en inglés. **No se muestra al usuario.** |
| `message` | string | Mensaje en español, mostrable |
| `path` | string | Ruta **interna** (sin `/api/v1`) |
| `fieldErrors` | `{ [campo]: string }` | **Solo aparece** en los errores de validación de Bean Validation (`@NotBlank`, `@Size`, `@NotNull`, `@DecimalMin`). Como mucho trae un mensaje por campo. Las claves son los nombres de los campos del JSON. |

Muchas reglas de negocio responden **400 sin `fieldErrors`**, solo con `message`. Por ejemplo: `numeroRegistro` según el rol, `pacienteId` que falta al editar una cita, `desde`/`hasta`, el rol incorrecto de una cuenta al vincularla. La UI debe mostrar ese `message` en el formulario.

Los errores que **no** vienen de clínica pueden no tener forma `ApiError`. Por ejemplo, la gateway o Nginx caídos o con timeout (502/503/504 con cuerpo HTML o vacío), o un error 500 inesperado. El cliente HTTP debe aguantar cuerpos que no sean JSON.

### 5.2 Presentación por clase de error

| Estado | Cuándo | Qué hace la UI |
|---|---|---|
| 400 con `fieldErrors` | validación | Mensaje bajo cada campo (con `aria-describedby`), foco en el primer campo con error. Resumen arriba si hay varios. |
| 400 sin `fieldErrors` | regla de negocio o formato | Aviso dentro del formulario o diálogo con `message`. |
| 401 | sin token, token caducado o inválido; en login, credenciales malas | En login: mensaje en el formulario. En el resto: cerrar sesión y redirigir al login con un aviso (§2.3). |
| 403 | el rol no tiene permiso, o el recurso no es suyo o no existe (§4.0) | «No tienes permiso para realizar esta acción» (o «El recurso no existe o no te pertenece» al consultar por id). Se mantiene la sesión. |
| 404 | el recurso no existe, o la cuenta no tiene perfil | Estado «no encontrado» en la vista de detalle. En acciones, aviso con `message` y recarga de la lista. Si es el caso «sin perfil», el aviso explicativo de RF-10, RF-20 o RF-41. |
| 409 | duplicados, cupo de coches, borrado con dependencias | Se muestra el `message` tal cual. Si es «El recurso entra en conflicto con uno existente» en un DELETE, se traduce al mensaje del contexto (RF-24, RF-28). |
| 405 | no debería ocurrir | Error genérico. |
| 502 | el parking (Garaje) no responde o da un error inesperado | Solo en `/profesional/coche/**`. Mensaje no bloqueante: «El servicio de parking no está disponible ahora mismo. Inténtalo más tarde.» y botón «Reintentar». El resto de la app sigue funcionando. |
| 5xx/red | gateway o backend caídos, timeout | «No se ha podido conectar con el servidor» y botón «Reintentar». No se cierra la sesión. |

### 5.3 Mensajes 502 del parking

Clínica devuelve 502 con estos mensajes:
- «No se pudo comunicar con el servicio de parking»: red o timeout.
- «Error del servicio de parking (HTTP n)»: el parking respondió 401, 403 o 5xx.
- «El servicio de parking no devolvió el número de matrículas…».

Los 400, 404 y 409 del parking llegan **traducidos** al mismo código, con el `message` original.

---

## 6. Reglas y trampas del backend (comprobadas en el código)

1. **PUT siempre sustituye el recurso entero.** Todos los PUT (paciente, profesional, cita, tratamiento, nómina) reemplazan todos los campos. Para editar se carga el recurso, se rellena el formulario y **se envían todos los campos**, también los que no se han tocado.
2. **Omitir `usuarioId` en un PUT de paciente o profesional desvincula la cuenta** (se pone a `null`). Después de eso, ese paciente recibe 404 en `/paciente/me`, `POST /cita` y `GET /cita`, y ese profesional recibe 404 en `/profesional/coche/**`, `POST /tratamiento` y `GET /nomina` (si es enfermero). La UI reenvía siempre el `usuarioId` actual.
3. **Un PUT de tratamiento sin `profesionalId` reasigna el tratamiento a quien edita.** Hay que enviar siempre el `profesionalId` actual, salvo que se quiera reasignar a propósito.
4. **Citas**:
   - Solo el PACIENTE puede **crearlas**. El personal no puede (403).
   - En un PUT, `profesionalId` y `fecha` son obligatorios para todos, y `pacienteId` es obligatorio para el personal.
   - El paciente que edita una cita suya puede cambiar de profesional, pero no de paciente (el `pacienteId` que envíe se ignora).
5. **El alcance de algunos GET depende del rol, con la misma URL**:
   - `GET /cita`: el paciente ve las suyas (ordenadas por fecha); el personal ve todas (sin orden).
   - `GET /tratamiento`: el paciente ve los suyos; el personal, todos.
   - `GET /nomina`: el médico ve todas; el enfermero, las suyas.

   La UI no debe dar por hecho el alcance y conviene que las etiquetas lo dejen claro («Mis citas» frente a «Todas las citas»).
6. **No existe `GET /profesional/me`.** Para saber cuál es el profesional logueado: `GET /profesional` y quedarse con el que cumpla `usuarioId === user.id` (el `user.id` viene del login o de `/auth/me`). Para el paciente sí existe `GET /paciente/me`.
7. **Los borrados con dependencias devuelven un 409 genérico** («El recurso entra en conflicto con uno existente»), sin decir cuáles son. Pasa con:
   - un paciente que tiene citas o tratamientos;
   - un profesional que tiene citas, tratamientos o nóminas.

   No hay borrado en cascada.
8. **Cupo de coches según el tipo de profesional**: médico 2 y enfermero 1. Lo da `maxCoches` en `ProfesionalResponse`.
   - Si se supera, 409.
   - Las matrículas son **únicas en todo el parking**: si la tiene otro profesional, 409 «La matrícula X ya está registrada».
   - El backend comprueba el cupo y después inserta, sin bloqueo: con dos altas simultáneas podría superarse. La UI debe desactivar el botón mientras el envío está en curso.
9. **Sin validaciones de agenda**: el backend acepta citas en el pasado y citas que se solapan con otras del mismo profesional o paciente. La UI impide las fechas pasadas y, si se quiere, avisa (sin bloquear) de los solapes que detecte en la agenda cargada.
10. **`dineroAlMes`**: el backend solo valida que sea ≥ 0. La columna es `numeric(10,2)`, así que el cliente limita a 2 decimales y a un máximo de 99 999 999,99.
11. **El historial y «dentro» se calculan a partir de las matrículas registradas *ahora*.** Si se da de baja una matrícula, sus estancias pasadas desaparecen de `/coche/historial` y, si el coche estaba dentro, también de `/coche/dentro`. Hay que avisarlo al confirmar la baja (RF-52).
12. **Borrar un profesional no borra sus matrículas del parking.** El parking es otro servicio y no hay borrado entre servicios. Hay que dar de baja los coches antes (aviso en RF-28).
13. **Zona horaria**:
    - Las fechas no llevan zona. La de una cita es la que envía el cliente.
    - Las horas del parking (`horaLlegada`/`horaSalida`) las pone el contenedor de Garaje con su zona por defecto, que **en Docker suele ser UTC** si no se configura `TZ`.
    - La UI muestra los valores tal cual (hora de pared) y no los convierte. Ver la duda D5.
14. **Username**: el backend lo recorta y lo pasa a minúsculas al registrarlo, y no distingue mayúsculas en el login.
15. **Matrícula**: el backend la recorta y la pasa a mayúsculas. Al borrarla va en la ruta, así que hay que codificarla. Lo normal es usar el valor que devuelve `GET /profesional/coche`.
16. **Búsquedas** (`/paciente/buscar`, `/profesional/buscar`):
    - Buscan subcadenas sin distinguir mayúsculas. **Sí distinguen acentos** («Lopez» no encuentra «López»).
    - Si el `nombre` está vacío o en blanco, 400: no hay que llamar con la caja vacía.
17. **Sin paginación ni ordenación en el servidor**, salvo las citas por paciente o profesional (fecha ascendente) y el historial del parking (llegada descendente). El resto se ordena y pagina en el cliente.
18. **Cualquier miembro del personal puede editar o borrar a cualquier profesional**, médicos incluidos, y cambiar sus cuentas vinculadas. No hay comprobación de propiedad en el CRUD de profesionales ni de pacientes.
19. **Vincular cuentas exige saber el id de la cuenta** (`usuarioId`), y no hay ningún endpoint para listar cuentas. En la práctica, las cuentas se vinculan solas al registrarse. El campo `usuarioId` de los formularios del personal es una opción «avanzada» y opcional.
20. **No se puede cambiar el tipo de un profesional** (de enfermero a médico o al revés). Habría que borrarlo y crearlo de nuevo.
21. **El token sigue siendo válido después del logout** hasta su `exp`, y no se puede renovar.

---

## 7. Requisitos no funcionales

- **RNF-01 Idioma**: toda la interfaz en **español** (textos, validaciones, fechas `dd/MM/yyyy HH:mm`, importes `1.234,56 €`, zona `es-ES`). Los valores de los enums se muestran traducidos: `EN_CURSO` como «En curso», `PARADO` como «Parado», `FINALIZADO` como «Finalizado», `MEDICO` como «Médico», `ENFERMERO` como «Enfermero/a».
- **RNF-02 Responsive**: se puede usar desde 360 px de ancho (móvil) hasta escritorio. Las tablas se convierten en tarjetas o tienen scroll interno en móvil, y la página no debe tener scroll horizontal.
- **RNF-03 Accesibilidad (mínimos WCAG 2.1 AA)**:
  - HTML semántico y todo usable con teclado, con el foco visible.
  - Cada campo con su `label`. Los errores, asociados al campo y anunciados (`aria-live`).
  - Contraste ≥ 4.5:1. El estado no se transmite solo con el color (las insignias de estado llevan texto).
  - Los diálogos de confirmación atrapan y devuelven el foco.
- **RNF-04 Estados de cada vista**:
  - *cargando*: skeleton o spinner, con los botones desactivados mientras se envía;
  - *vacío*: mensaje y acción principal;
  - *error*: mensaje y «Reintentar»;
  - *éxito*: aviso breve («Cita creada», etc.).
- **RNF-05 Confirmación** antes de cualquier acción destructiva (DELETE, desvincular una cuenta, cambiar a FINALIZADO).
- **RNF-06 Sesión**: lo descrito en §2.3 (token en memoria + `sessionStorage`, cierre de sesión automático al expirar y ante un 401, vuelta a la ruta anterior después del login).
- **RNF-07 Seguridad en el navegador**:
  - **Ningún secreto** en el bundle ni en la configuración del cliente: ni `X-API-Key`, ni `JWT_SECRET`, ni URLs internas.
  - No se interpreta HTML que venga de la API: se pinta como texto, por XSS. El token nunca aparece en URLs ni en logs.
  - El control de acceso de la UI es solo de usabilidad. El backend es quien aplica los permisos.
- **RNF-08 Mismo origen**: todas las llamadas usan rutas relativas `/api/v1/clinica/...`, sin CORS. En desarrollo, el proxy del dev-server pasa `/api` a `http://localhost:8080`.
- **RNF-09 Docker**:
  - Build multi-etapa: se compila y después se sirve con Nginx.
  - Nginx hace proxy de `/api/` a `http://api-gateway:8080` y tiene el fallback de la SPA a `index.html`.
  - El contenedor `frontend` va en el `docker-compose.yml` común y es el único con un puerto publicado para el navegador.
- **RNF-10 Cliente HTTP centralizado**: un único módulo añade el `Authorization`, interpreta `ApiError`, gestiona el 401 de forma global y aguanta cuerpos que no son JSON. Tiene tipos o modelos con los esquemas del §4.
- **RNF-11 Rendimiento razonable**: se cachean en la sesión las listas de profesionales y pacientes que se usan para resolver nombres (RF-02), y se invalidan después de crear, editar o borrar.
- **RNF-12 Validación en el cliente** idéntica a la del §4 (obligatorios, longitudes, mínimo de 6 en la contraseña, importe ≥ 0, fechas futuras). No sustituye a la del servidor: los errores del servidor se siguen mostrando.

---

## 8. Matriz de trazabilidad

Rutas relativas a `/api/v1/clinica`. P = PACIENTE, M = MEDICO, E = ENFERMERO.

| Endpoint | RF | Roles | Pantalla |
|---|---|---|---|
| POST `/auth/register` | RF-05 | visitante | Registro |
| POST `/auth/login` | RF-03 | visitante | Login |
| GET `/auth/me` | RF-04, RF-10, RF-20 | P, M, E | (arranque de sesión), Mi perfil |
| POST `/paciente` | RF-22 | M, E | Pacientes › Alta |
| GET `/paciente` | RF-02, RF-21 | M, E | Pacientes, selectores de paciente |
| GET `/paciente/me` | RF-02, RF-10 | P | Mi perfil, Inicio paciente |
| GET `/paciente/buscar` | RF-21, RF-34 | M, E | Pacientes, selector de paciente |
| GET `/paciente/{id}` | RF-23 | M, E, P (propio) | Ficha de paciente |
| PUT `/paciente/{id}` | RF-23 | M, E | Ficha › Editar |
| DELETE `/paciente/{id}` | RF-24 | M, E | Pacientes |
| POST `/profesional/medico` | RF-26 | M, E | Profesionales › Alta |
| POST `/profesional/enfermero` | RF-26 | M, E | Profesionales › Alta |
| GET `/profesional` | RF-02, RF-11, RF-20, RF-25, RF-50 | P, M, E | Profesionales, selectores, arranque del personal, Mis coches (cupo) |
| GET `/profesional/medico` | RF-11, RF-25 | P, M, E | Profesionales (filtro) |
| GET `/profesional/enfermero` | RF-11, RF-25 | P, M, E | Profesionales (filtro) |
| GET `/profesional/buscar` | RF-11, RF-25 | P, M, E | Profesionales |
| GET `/profesional/{id}` | RF-11, RF-25 | P, M, E | Detalle o ficha de profesional |
| PUT `/profesional/{id}` | RF-27 | M, E | Ficha › Editar |
| DELETE `/profesional/{id}` | RF-28 | M, E | Profesionales |
| POST `/profesional/coche` | RF-51 | M, E | Mis coches |
| GET `/profesional/coche` | RF-50 | M, E | Mis coches |
| DELETE `/profesional/coche/{matricula}` | RF-52 | M, E | Mis coches |
| GET `/profesional/coche/dentro` | RF-53, RF-60 | M, E | Mis coches › Dentro ahora, Inicio del personal |
| GET `/profesional/coche/historial` | RF-54 | M, E | Mis coches › Historial |
| POST `/cita` | RF-13 | P | Mis citas › Pedir cita |
| GET `/cita` | RF-12, RF-30, RF-61 | P (las suyas), M, E (todas) | Mis citas, Agenda › Todas, Inicio paciente |
| GET `/cita/{id}` | RF-14, RF-30 | M, E, P (propio) | Detalle o edición de cita |
| GET `/cita/paciente/{id}` | RF-12, RF-23 | M, E, P (propio) | Ficha de paciente (Mis citas, alternativa) |
| GET `/cita/profesional/{id}` | RF-30, RF-60 | M, E | Agenda, Inicio del personal |
| PUT `/cita/{id}` | RF-14, RF-31 | P (propio), M, E | Editar cita |
| DELETE `/cita/{id}` | RF-15, RF-32 | P (propio), M, E | Mis citas, Agenda |
| POST `/tratamiento` | RF-34 | M, E | Tratamientos › Alta |
| GET `/tratamiento` | RF-16, RF-33, RF-61 | P (los suyos), M, E (todos) | Mis tratamientos, Tratamientos, Inicio paciente |
| GET `/tratamiento/{id}` | RF-16, RF-35 | M, E, P (propio) | Detalle o edición de tratamiento |
| GET `/tratamiento/paciente/{id}` | RF-16, RF-23, RF-33 | M, E, P (propio) | Ficha de paciente, Mis tratamientos (alternativa) |
| GET `/tratamiento/profesional/{id}` | RF-25, RF-33 | M, E | Tratamientos (mis tratamientos), Ficha de profesional |
| PUT `/tratamiento/{id}` | RF-35 | M, E | Editar tratamiento / Cambiar estado |
| DELETE `/tratamiento/{id}` | RF-36 | M, E | Tratamientos |
| POST `/nomina` | RF-40 | M | Nóminas › Alta |
| GET `/nomina` | RF-40, RF-41 | M (todas), E (las suyas) | Nóminas / Mis nóminas |
| GET `/nomina/{id}` | RF-40, RF-41 | M, E (propio) | Detalle o edición de nómina |
| GET `/nomina/profesional/{id}` | RF-25, RF-40, RF-41 | M, E (propio) | Nóminas (filtro), Ficha de profesional |
| PUT `/nomina/{id}` | RF-40 | M | Nóminas › Editar |
| DELETE `/nomina/{id}` | RF-40 | M | Nóminas |
| POST `/api/v1/parking/estancia`, POST `…/estancia/sale`, GET `…/estancia/dentro` | — | barrera (X-API-Key) | **No los usa la web** |

---

## 9. Dudas abiertas y decisiones pendientes (para el estudiante)

- **D1. Stack del frontend.** El enunciado no obliga a ninguno, pero da más nota a una solución íntegramente en .NET y pide justificar los lenguajes o frameworks adicionales. Opciones:
  - Blazor WebAssembly (.NET), que suma puntos en el criterio .NET y también se sirve como estáticos desde Nginx.
  - Un framework JS/TS (React, Vue, Angular), que habría que justificar en la memoria.
- **D2. Registro con elección de rol.** El backend deja que cualquiera se registre como MEDICO o ENFERMERO (§2.4). ¿Se deja así en la UI, se limita el registro público a PACIENTE (solo cosmético, la API seguiría abierta) o se cambia el backend (por ejemplo, que el alta de personal la haga un MEDICO)? Afecta a la seguridad que se evalúa.
- **D3. Dónde guardar el token.** La propuesta es memoria + `sessionStorage` (se mantiene al pulsar F5 y se pierde al cerrar la pestaña). Alternativas: solo en memoria (más seguro, pero se pierde con F5) o `localStorage` (se mantiene entre pestañas, pero queda más expuesto a XSS).
- **D4. Cómo se demuestra la barrera en el vídeo.** La web no la usa (§0.3). ¿Basta con curl/Postman/Swagger con la API Key, o se quiere una pequeña herramienta aparte de «simulador de barrera» que no esté en el bundle público, con la clave en el servidor? Mientras no haya entradas y salidas, «Dentro ahora» e «Historial» saldrán vacíos.
- **D5. Zona horaria.** ¿Se fija `TZ=Europe/Madrid` en los contenedores de Garaje y clínica para que las horas del parking coincidan con la hora local? Si no, la UI mostrará horas en UTC (§6.13).
- **D6. Vincular cuentas desde los formularios del personal.** Sin un endpoint que liste cuentas, el campo `usuarioId` solo es útil si se conoce el id. ¿Se oculta, se deja como campo avanzado o se añade un endpoint al backend?
- **D7. Mejoras de agenda.** ¿Se añaden en el backend la validación de fecha futura y de solapes (ahora solo existe la del cliente, §6.9)? ¿Se quiere que el personal pueda crear citas para un paciente (ahora no puede)?
- **D8. Borrados con dependencias.** ¿Basta con el 409 genérico traducido por la UI (§6.7), o se quiere que el backend devuelva un mensaje específico, o que borre o marque las dependencias?
- **D9. Historial que se pierde al dar de baja un coche** (§6.11). ¿Es el comportamiento que se quiere, o el historial debería conservar las matrículas dadas de baja?
- **D10. Permisos del ENFERMERO.** Ahora puede crear, editar y borrar médicos y pacientes y cambiar las cuentas vinculadas a cualquier profesional (§6.18). ¿Se acepta o se restringe en el backend?
- **D11. Vista de calendario de la agenda.** ¿Basta con la lista por rango, o se quiere una vista semanal o mensual (RF-30)?
- **D12. Datos de prueba.** El enunciado los exige. Hay que definir los usuarios semilla (al menos un paciente, un médico y un enfermero, con citas, tratamientos, nóminas y matrículas) y si se cargan con un script o a través de la API.
