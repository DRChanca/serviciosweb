# Clínica Tilo · Manual de implementación

Abrir [la guía visual](prototipo/index.html) directamente. Los datos son ficticios. Las páginas HTML ilustran estados independientes, sin API ni persistencia. El menú móvil, el selector de rol y el diálogo de cita sirven para probar la interacción. Los botones de gestión son muestras visuales. El contrato de [requisitos](requisitos.md) determina los cuerpos y permisos.

## Lenguaje visual

Cuatro hojas forman una cruz en negativo. Copiar el SVG de la marca del prototipo. Barra verde pino continua, superficie blanca sobre gris verdoso y menta para la próxima cita y la selección. Reservar la composición grande para el dato más útil. Evitar métricas de relleno. Importar una sola vez tokens.css y después base.css. Tema claro explícito.

Contrastes WCAG calculados con luminancia relativa, redondeados. Las variables llevan prefijo --.

|Texto / fondo|Relación|
|---|---:|
|ink #163537 / canvas #f5f7f5|12,20|
|muted #506568 / paper #fff|6,17|
|blanco / brand #006960|6,58|
|brand / mint #daf4e9|5,67|
|amber #774400 / sand #fff0d4|7,15|
|blue #284e82 / ice #e7effc|7,25|
|danger #ac303a / rose #fff0ef|5,86|
|blanco / pine #103f40|11,62|
|muted / slate #eaf0ef|5,35|

Georgia regular 32–44 px para el título y la próxima cita, 26 para marca. Sistema 20 seminegrita para secciones, 16 para lectura y controles, 14 para tablas y ayuda, 13 insignias, 12 mayúsculas solo para contexto. Interlineado 1,5 y cifras tabulares. Escala s1–s6, s8, s10, s12 de 4, 8, 12, 16, 20, 24, 32, 40 y 48 px. Usar 8 entre etiqueta y control, 12 entre acciones, 24 entre bloques, 32 tras cabecera. Radio 8 en controles, 16 en paneles y 99 en insignias. Borde line y sombra shadow mínima en tarjetas, float solo en diálogo y aviso flotante. Cambio de fondo 150 ms, pulso de carga 1,4 s, sin desplazamientos. Desactivar ambos con movimiento reducido.

## Rutas y navegación · RF-01, RF-02, RF-04, RF-20

V visitante, P paciente, M médico, E enfermero, S ambos sanitarios, A cualquier sesión. Los detalles se abren desde la fila. Altas, ediciones y confirmaciones son diálogos sobre la misma URL.

|Ruta SPA|Pantalla|Acceso|
|---|---|---|
|/|Resolver sesión e ir al inicio o login|Todos|
|/login, /registro|Acceso, crear cuenta|V|
|/inicio|Inicio del paciente o del personal según rol|A|
|/perfil|Mi perfil|P|
|/mis-citas|Mis citas y petición|P|
|/mis-tratamientos, /mis-tratamientos/:id|Seguimiento y detalle propio|P|
|/profesionales, /profesionales/:id|Directorio y ficha, gestión solo S|A|
|/pacientes, /pacientes/:id|Lista y ficha|S|
|/agenda|Agenda y todas las citas|S|
|/tratamientos, /tratamientos/:id|Lista y detalle editable|S|
|/nominas, /nominas/:id|Gestión de nóminas|M|
|/mis-nominas, /mis-nominas/:id|Lectura propia|E|
|/mis-coches|Autorizaciones, dentro e historial|S|
|/403, *|Acceso restringido, página no encontrada|Todos|

Menú P en orden Inicio, Mis citas, Mis tratamientos, Profesionales, Mi perfil. S ve Inicio, Agenda, Pacientes, Profesionales, Tratamientos, Nóminas (E ve Mis nóminas), Mis coches. Barra fija lateral de 238 px con nombre, rol y Cerrar sesión al pie. Hasta 800 px, cabecera en flujo con marca y Menú que despliega esas mismas opciones y cuenta, se cierra al navegar o pulsar Escape. Mantener padre activo en detalle. La marca vuelve al inicio. Sin sesión, solo enlaces de acceso y registro.

Esperar restauración antes de montar rutas privadas. Sin sesión guardar destino interno permitido y sustituir por /login. Con sesión en acceso público ir a /inicio. Rol incorrecto muestra /403 y «Volver al inicio», decisión del encargo que sustituye la redirección automática de RF-01. Ruta desconocida muestra «404 · Página no encontrada» y enlace a inicio o acceso. Ambas páginas son locales e inmediatas.

Guardar accessToken, user y caducidad absoluta (ahora + expiresIn × 1000 ms) en memoria y sessionStorage. Revalidar con GET /auth/me al recargar. Si la cuenta desapareció, limpiar sesión y explicar «La cuenta ya no existe». Al vencer el plazo o recibir 401 protegido, cancelar peticiones, vaciar datos y token una sola vez, conservar únicamente ruta interna y mostrar «Tu sesión ha caducado» en login. Tras login volver si sigue autorizada, en otro caso /inicio. Salida voluntaria limpia también destino. Sin renovación ni logout remoto.

Resolver nombres mediante GET /profesional y, para S, /paciente, para P /paciente/me. Mapas por id en memoria, invalidar tras alta, edición o baja y recalcular perfil. Si falta nombre usar #id. user.id es cuenta. Buscar mi profesional por usuarioId === user.id. Si falta, avisar «Tu cuenta no tiene ficha profesional. Contacta con la clínica». Usar todas las citas, ocultar filtro propio, bloquear coches, alta de tratamiento y nóminas propias de E. M conserva gestión global.

## Patrones

~~~text
LISTA                         DETALLE
|nav| Título       [+ Alta]   |nav| ← Lista
|   | Buscar  Filtro [Ver]    |   | Nombre      [Editar]
|   | Nombre Estado Acción    |   | Datos y vínculo
|   | …      …      Ver       |   | Citas
|   | Anterior 1/3 Siguiente  |   | Tratamientos

FORMULARIO                    INICIO
+------------------------+    |nav| Fecha
| Título                 |    |   | Hola, nombre    [Acción]
| Aviso si procede       |    |   | Próxima cita / agenda
| Etiqueta               |    |   | Fecha · hora · persona
| [valor               ] |    |   | Ver todas →
| Ayuda o error          |    |   | Tratamientos / parking
|      [Volver] [Guardar]|    |   | Ver detalle →
+------------------------+
~~~

### Contrato común de todas las pantallas

- Cada región remota carga con Skeleton de su altura aproximada. Conservar cabecera, filtros y datos previos durante actualización, marcar aria-busy y descartar respuestas antiguas. Fallo local muestra ErrorState con Reintentar. En detalle 404, «No se ha encontrado el registro» y volver al listado. Para 403 por propiedad «El recurso no existe o no te pertenece». En acciones, 403 «No tienes permiso para realizar esta acción» sin cerrar sesión. En 404 de acción conservar formulario, mostrar message y refrescar datos relacionados. Las excepciones de perfil prevalecen.
- Lista vacía sin filtros muestra «Aún no hay …» y alta si se permite. Con filtros, «Sin resultados» y Limpiar filtros. Detalles sin relaciones muestran vacío en cada bloque. Si faltan opciones de selector, «No hay opciones disponibles», desactivar envío y permitir recarga. Altas empiezan en blanco salvo valores indicados. Ediciones esperan GET por id y precargan el recurso. Un PUT incluye todos los campos indicados aunque no cambien. Nunca enviar el id de la ruta en el cuerpo.
- Validar al salir y enviar. Texto obligatorio sin espacios solos «Completa este campo», longitud «Máximo N caracteres», selección «Selecciona una opción», id numérico entero «Introduce un identificador entero». Marcar opcionales. En 400 asociar fieldErrors por clave al control, enfocar el primero y resumir varios arriba. Si falta fieldErrors o hay 409 mostrar message dentro del formulario salvo traducciones indicadas. Nunca mostrar HTML, error, path ni trazas. Red, 405, 5xx o respuesta inesperada incluso vacía o HTML, «No se ha podido conectar con el servidor» y Reintentar. Mantener sesión. En 502 de coches aislar el bloque con «El servicio de parking no está disponible ahora mismo. Inténtalo más tarde.» y Reintentar.
- Sin cambios optimistas. Bloquear doble envío y cambiar texto a «Guardando…». Tras 201, 200 o 204 sin cuerpo, cerrar, invalidar y recargar listas, ficha y resúmenes afectados. Ante timeout comprobar datos antes de repetir una escritura. Toast de éxito durante 4 s, sustantivo y participio, «Cita creada», «Cambios guardados». Errores persistentes. Para cada DELETE identificar el registro y consecuencias, «Esta acción no se puede deshacer», Volver y verbo concreto en rojo. Mantener diálogo abierto ante fallo.
- Fechas es-ES dd/MM/yyyy HH:mm. Tratar como hora de pared incluso en parking. Separar componentes, aceptar segundos y fracciones de 1–9 cifras opcionales. Emitir yyyy-MM-ddTHH:mm:ss completando :00, sin Z, offset ni toISOString. En filtros usar URLSearchParams. Rango de días inclusivo desde T00:00:00 hasta T23:59:59, ambos vacíos o ambos completos. «Indica ambas fechas» y «Hasta debe ser igual o posterior a Desde». Comparar días del historial por parte de fecha. No inferir zona de Garaje.
- Buscar al escribir con espera de 300 ms, recortar, usar /buscar?nombre= solo con contenido. Subcadena sin distinguir caja, conservar acentos. Ordenar por nombre con es-ES salvo criterio específico. Filtrar y ordenar antes de paginar localmente en bloques de 10, volver a primera página al filtrar. En agenda mantener grupos diarios.

## Pantallas y operaciones

### Acceso y registro · RF-03, RF-04, RF-05

Tarjeta centrada con marca, h1, aviso, campos apilados, acción y enlace cruzado. POST /auth/login con username texto y password contraseña obligatorios, sin recortar contraseña. 401 «Usuario o contraseña incorrectos». En registro POST /auth/register, rol select PACIENTE por defecto, MEDICO o ENFERMERO. Solo MEDICO muestra y exige numeroRegistro texto 100, limpiar y omitir al cambiar. nombre texto opcional 150, vacío usa username. username obligatorio 100, explicar minúsculas. password 6–100 «Usa entre 6 y 100 caracteres» y repetir contraseña local «Las contraseñas no coinciden». 409 por usuario o registro duplicado. Ambos guardan AuthResponse, el alta lleva directamente a /inicio. Registro público de personal es una vulnerabilidad del servidor.

### Inicio y perfil P · RF-10, RF-61

Saludo con nombre de /paciente/me. Bloque destacado con primera fecha futura de /cita, profesionalId resuelto y enlace Mis citas. Debajo /tratamiento?estado=EN_CURSO con nombre, profesionalId, estado y enlace al seguimiento. Vacíos «No tienes próximas citas» con Pedir cita y «No tienes tratamientos en curso». En /perfil mostrar nombre y username, rol de /auth/me en lectura. 404 de /paciente/me muestra «Tu cuenta no tiene ficha de paciente. Contacta con la clínica» y desactiva citas y tratamientos, también por URL. Mantener directorio disponible.

### Inicio S · RF-20, RF-60

Fecha y saludo, dos tarjetas independientes. Para hoy /cita/profesional/{id} con ambos límites, fecha y pacienteId resuelto, «No tienes citas hoy». Al lado /profesional/coche/dentro con matricula y horaLlegada. Enlaces Agenda, Mis coches, Pacientes y Tratamientos. Aplicar vacío y 502 de parking solo a su tarjeta.

### Pacientes · RF-21, RF-22, RF-23, RF-24

Buscar sobre /paciente. Tabla id, nombre enlazado y cuenta vinculada si usuarioId != null. Orden por nombre reversible. Nuevo paciente abre alta. Ficha /paciente/{id} con esos campos y número de cuenta, Editar y Eliminar. Dos tablas independientes /cita/paciente/{id} y /tratamiento/paciente/{id} con columnas y acciones de agenda y tratamientos, omitir paciente repetido. Filtro estado opcional. POST /paciente y PUT /paciente/{id} con nombre texto obligatorio 150 y usuarioId según regla de vínculo. Confirmar «¿Eliminar a Ana López?» aclarando que la cuenta permanece. 409 genérico «No se puede eliminar: el paciente tiene citas o tratamientos asociados. Elimínalos primero».

**Vínculo común a pacientes y profesionales.** En Avanzado, «Id de cuenta a vincular», number step 1 opcional, sin buscador de cuentas. Reenviar usuarioId original incluso con panel cerrado. Para quitarlo exigir Desvincular y confirmación antes de enviar null. Confirmar también sustitución de cuenta. Advertir pérdida de citas y tratamientos propios para paciente o de Mis coches y Mis nóminas propias para profesional. 404 cuenta inexistente, 400 rol incompatible, 409 vínculo ocupado.

### Profesionales · RF-11, RF-25, RF-26, RF-27, RF-28

Listado /profesional, tipo Todos, Médicos (/medico), Enfermeros (/enfermero). Al buscar combinar /buscar y filtro local tipo. Ficha /profesional/{id}. P ve nombre, tipo, numeroRegistro solo médico y Pedir cita preseleccionando profesionalId. S añade maxCoches, vínculo usuarioId, alta y acciones de ficha. Enlaces a /agenda y /tratamientos con ?profesionalId=id y para M también /nominas filtrada.

Alta elige tipo primero. POST /profesional/medico o /profesional/enfermero. PUT /profesional/{id} deja tipo fijo. En ambos nombre texto obligatorio 150, usuarioId avanzado y solo MEDICO numeroRegistro texto obligatorio 100 único, 409 duplicado. Omitir tipo, maxCoches y registro de enfermería. Confirmación de baja «Sus matrículas seguirán en el parking. Dale de baja los coches antes de eliminar la ficha» indicando que debe hacerlo su titular. 409 genérico «No se puede eliminar: el profesional tiene citas, tratamientos o nóminas asociados. Elimínalos primero».

### Mis citas y agenda · RF-12, RF-13, RF-14, RF-15, RF-30, RF-31, RF-32

P separa /cita en Próximas y Pasadas ascendentes con fecha, profesionalId resuelto, Editar y Cancelar cita. Vacío con Pedir cita. S elige profesionalId propio por defecto y desde/hasta date. Aplicar a /cita/profesional/{id}. Todas las citas usa /cita con rango local. Orden ascendente por fecha, h2 por día y filas hora, pacienteId, profesionalId y acciones. Sin altas de personal. Vacío «No hay citas en este periodo», quitar rango.

POST /cita solo P con profesionalId select obligatorio y fecha datetime-local obligatoria. PUT /cita/{id} siempre esos dos y solo S añade pacienteId select obligatorio. Comprobar de nuevo al enviar «Elige una fecha y hora futuras». Si hay coincidencia exacta conocida, avisar sin bloquear. 404 de profesional refresca selector. 403 de cita propia refresca lista. Confirmar «¿Cancelar la cita del 15/01/2027 a las 10:30 con Luis García?» con Mantener cita y Cancelar cita. DELETE /cita/{id}.

### Tratamientos · RF-16, RF-33, RF-34, RF-35, RF-36

`/tratamiento` con estado opcional. Tabla y detalle por id con nombre, profesionalId, estado y solo S pacienteId. P lectura propia, vacío «Aún no tienes tratamientos». S puede elegir todos, propios o profesional concreto vía /tratamiento/profesional/{id} con estado local. Por paciente usar /tratamiento/paciente/{id}?estado= omitiendo parámetro vacío.

POST /tratamiento con nombre texto obligatorio 150, pacienteId obligatorio con búsqueda y selector, estado select opcional por defecto EN_CURSO. Omitir profesionalId, mostrar profesional actual. PUT /tratamiento/{id} con nombre, pacienteId, estado obligatorio y profesionalId select obligatorio precargado incluso al usar Cambiar estado. Permitir cualquier transición. Confirmar al pasar a FINALIZADO «¿Marcar como finalizado este tratamiento?» con nombre y paciente. Confirmar por separado Eliminar tratamiento antes del DELETE por id.

### Nóminas · RF-40, RF-41

Tabla y detalle de /nomina con id, profesionalId y dineroAlMes alineado a derecha, agrupación de miles española y dos decimales (1.234,56 €). M filtra por /nomina/profesional/{id}. E solo lectura propia sin filtro, 404 de lista explica falta de ficha. Vacío «Aún no tienes nóminas» para E. M crea con POST y edita con PUT /nomina/{id}, siempre profesionalId select obligatorio y dineroAlMes texto inputMode decimal obligatorio. Admitir coma o punto decimal, convertir a número JSON, «Introduce un importe entre 0 y 99.999.999,99 € con hasta dos decimales». Confirmar baja con profesional e importe. No inventar conceptos ni periodos.

### Mis coches · RF-50, RF-51, RF-52, RF-53, RF-54

Base /profesional/coche siempre por sesión. Primera tarjeta matricula y acción Dar de baja por fila, recuento de lista / maxCoches de ficha propia. Con n ≥ máximo desactivar Añadir y explicar «Has alcanzado el cupo. Da de baja un coche para añadir otro». Vacío con Añadir coche. POST matricula texto obligatorio 20, previsualizar trim y mayúsculas. Distinguir 409 por matrícula ya registrada o máximo alcanzado, recargar cupo. DELETE /{matricula} con encodeURIComponent del valor devuelto. Confirmar «Si das de baja 1234LKM, dejarás de ver sus estancias en el historial y en Dentro ahora». 404 comprobar perfil o matrícula ajena y actualizar.

Segunda tarjeta /dentro por horaLlegada ascendente, matricula, horaLlegada y Actualizar. «Ninguno de tus coches está dentro ahora». Abajo /historial por horaLlegada descendente, filtros locales matricula select y desde/hasta date por llegada. Tabla matricula, horaLlegada, horaSalida y duración en horas y minutos por resta de componentes de reloj sin ajuste de zona. Si horaSalida es null mostrar Dentro y duración «—». Vacío «Todavía no hay estancias». Recargar los tres bloques al cambiar matrículas. Nunca usar la barrera.

## Contrato de componentes y clases

Props comunes children y className opcionales. Usar elementos nativos y SVG de trazo 20 px .icon.

|Componente y props|Estructura CSS|
|---|---|
|AppShell(user,role,items,onLogout,children)|.shell con aside.sidebar, .brand .mark, .mobile-menu, .nav, .account y main.main.stack. Añadir .is-open al aside en móvil. Acceso usa .auth > .card.stack|
|NavItem(to,label,icon,active)|.nav-item con aria-current=page solo activo|
|PageHeader(context,title,actions)|.page-header con .stack.tight, .eyebrow, h1 y .actions|
|Card(title,actions,featured,children)|section.card.stack, .row.between y h2, .feature opcional|
|DataTable(caption,columns,rows,rowKey,sort,onSort)|table.table, caption.sr-only, th scope col. Columna key,label,render,align. Cada td lleva data-label igual a cabecera o vacío en acciones. Hasta 1050 px filas apiladas etiquetadas. Usar .right en cantidades|
|Pagination(page,total,pageSize,onChange)|nav.row.between, Anterior, página de total, Siguiente. Ocultar si solo una|
|Badge(value)|.badge + .badge-active En curso, Dentro o Enfermero/a, .badge-paused Parado, .badge-info Médico, sin modificador Finalizado|
|Button(variant,type,loading,disabled,icon,onClick)|button o enlace .btn, base secundario, .btn-primary, .btn-ghost o .btn-danger. .danger para texto de baja|
|FormField(id,label,hint,error,required,children)|.field con label, .input, .hint y .field-error|
|Select(value,options,onChange), DateTimeInput(value,min,onChange), SearchInput(value,onChange,onClear)|select o input datetime-local o search .input dentro de FormField. options con value y label. .toolbar para filtros|
|Modal(open,title,onClose,children), ConfirmDialog(open,title,description,confirmLabel,onConfirm,busy)|dialog.dialog con form.stack y .actions|
|Toast(message,onDismiss), EmptyState(title,action), ErrorState(message,onRetry), Skeleton(rows)|.toast, .empty.stack, .alert y .skeleton por línea|
|Utilidades|.grid dos columnas iguales hasta apilar a 1050, .stack vertical, .row flexible, .between separa, .tight reduce hueco, .grow ocupa sobrante, .muted secundario, .display cifra destacada, .sr-only lectura asistida|

## Comprobaciones de accesibilidad

- Un h1, orden de encabezados, enlace para saltar a main, foco en título al navegar. Menú con aria-expanded y aria-controls. Botones reales para acciones, enlaces para destinos, nombre específico por registro, SVG decorativo aria-hidden.
- Recorrer con Tab y Mayús+Tab, activar con teclado, foco visible, áreas de 44 px. Dialog con showModal(), aria-labelledby, foco inicial en campo o acción segura, contener foco, Escape cierra y devolver al origen o título si se eliminó la fila.
- label asociado, aria-invalid y aria-describedby con ayuda y error. role=alert para fallos, status para éxito y recuentos. Skeleton oculto a lectores con anuncio de carga. Orden con aria-sort. Mantener semántica de tabla en móvil y probar lector de pantalla.
- Verificar contraste 4,5:1 en texto y 3:1 en controles, etiquetas de estado además del color, zoom 200 %, teclado móvil, 360 px y prefers-reduced-motion.

## Reparto sin colisiones

1. **Base**, antes de paralelizar. Posee configuración Vite, entrada src/main.tsx, src/App.tsx y src/router.tsx, src/styles/, src/api/{client,types,directory}.ts, src/auth/ (sesión, guards y páginas de acceso), src/components/ (inventario, 403 y 404). React 19, TypeScript y react-router. Centralizar Bearer y JSON en /api/v1/clinica, sin secretos, sin HTML remoto ni tokens en logs. Vite y Nginx proxifican /api, fallback SPA. Acordar exportaciones y registrar rutas desde esta fase.
2. **Inicio** posee src/features/inicio/ con InicioPage y PerfilPage, ambos resúmenes y perfil P.
3. **Pacientes** posee src/features/pacientes/ con PacientesPage y PacientePage, diálogos y tablas de ficha.
4. **Profesionales** posee src/features/profesionales/ con ProfesionalesPage y ProfesionalPage para ambos modos.
5. **Citas** posee src/features/citas/ con MisCitasPage, AgendaPage y CitaDialog. Aceptar /mis-citas?nueva=1 con profesionalId opcional.
6. **Tratamientos** posee src/features/tratamientos/ con TratamientosPage y TratamientoPage, adaptar al rol.
7. **Nóminas** posee src/features/nominas/ con NominasPage y NominaPage según rol.
8. **Parking** posee src/features/coches/ con MisCochesPage y sus tres regiones.

Cada paquete desde el segundo escribe solo en su carpeta. Componentes PascalCase.tsx con exportación nombrada, páginas sufijo Page, hooks useNombre.ts, llamadas locales api.ts sobre cliente común, pruebas Nombre.test.tsx. Compartir datos mediante directorio común y enlaces de ruta, sin importar pantallas de otro dominio. Base integra cambios compartidos. Justificar React y TypeScript en la memoria por reutilización de vistas por rol y contratos tipados.
