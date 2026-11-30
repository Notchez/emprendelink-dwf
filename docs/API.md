
# API REST — EmprendeLink DWF

> **Sprint IV:** los endpoints ya implementados en Sprint III se conservan sin cambiar su contrato. `ApiAuthenticationFilter` utiliza `AccessPolicy` Spring; `ApiErrorPolicy` define mensajes comunes para mappers, respuestas REST sin cuerpo y despacho de errores del contenedor. La corrección funcional de filtros de catálogo y la verificación de DEF-001/DEF-002 pertenecen al Integrante 2 y QA. Validar JSON y códigos HTTP desplegados antes de cerrar defectos.

## 1. Objetivo

Contrato de integración para el Sprint III (Fase 3).

La API permite consultar emprendimientos y publicaciones, gestionar pedidos autorizados y consumir la aplicación mediante HTTP/JSON.

La API REST utiliza JAX-RS, CDI y los Services existentes. No implementa una segunda capa de negocio o persistencia.

Este documento define la versión 1 del contrato para que backend, seguridad y cliente externo trabajen sobre las mismas convenciones.

**Estado:** contrato v1 implementado en Sprint III; correcciones y verificación final en Sprint IV.

## 2. URL base

Contexto de la aplicación:

```text
/emprendelink
```

Prefijo REST:

```text
/api/v1
```

URL local:

```text
http://localhost:8080/emprendelink/api/v1
```

Ejemplo:

```http
GET /emprendelink/api/v1/publicaciones
```

El puerto depende de la configuración de GlassFish. Las pruebas locales del catálogo en Sprint IV se realizaron utilizando el puerto 8081.

## 3. Convenciones generales

- Solicitudes y respuestas JSON con `application/json`.
- Nombres de propiedades en `camelCase`.
- IDs como números enteros positivos.
- Importes monetarios como números JSON decimales.
- Enumeraciones con los nombres oficiales de Java.
- Fechas como cadenas ISO 8601, sin zona horaria cuando el valor de dominio sea `LocalDateTime`.
- Las colecciones vacías devuelven `200 OK` con `[]`.
- Los recursos individuales inexistentes o no visibles devuelven `404 Not Found`.
- Las respuestas `204 No Content` no incluyen cuerpo.
- No exponer entidades JPA directamente.
- No devolver contraseñas, hashes, credenciales, SQL ni stack traces.
- No confiar en IDs de usuario enviados por el cliente; la identidad se obtiene de la sesión.

## 4. Autenticación y seguridad

### 4.1 Mecanismo

La versión 1 utilizará sesiones HTTP administradas por GlassFish.

Se reutiliza:

```text
AutenticacionService.autenticar(correo, contrasena)
```

La sesión almacena al usuario bajo:

```text
usuarioAutenticado
```

La API ofrecerá operaciones REST de login, consulta de sesión y logout.

El navegador conserva la cookie de sesión. Las peticiones autenticadas deben enviarla.

**No se utilizarán JWT ni Basic Authentication en v1.**

### 4.2 Protección de operaciones

En cada solicitud protegida, el backend debe comprobar:

1. Existencia de una sesión válida.
2. Identidad del usuario.
3. Existencia y estado activo del usuario en la base de datos.
4. Rol autorizado.
5. Propiedad del recurso cuando corresponda.

No se debe confiar únicamente en el usuario almacenado en sesión si su estado o rol pudo cambiar después de iniciar sesión.

### 4.3 Protección CSRF

Toda solicitud autenticada que modifique datos deberá incluir:

```http
X-CSRF-Token: <token-de-la-sesion>
```

El token se entrega al iniciar sesión y al consultar `/auth/me`.

Debe ser impredecible, asociado a la sesión y comprobado por el servidor.

Las operaciones protegidas de escritura rechazan solicitudes sin token o con token incorrecto.

El login inicial se trata separadamente porque todavía no existe una sesión autenticada.

### 4.4 Origen del cliente

La integración inicial utilizará el mismo origen HTTP para frontend y API.

El proyecto cliente puede mantenerse en un directorio independiente y publicarse desde el mismo servidor durante la demostración.

No habilitar CORS permisivo ni cookies cross-site sin una decisión de integración revisada por el equipo.

Para cualquier despliegue no local, utilizar HTTPS y configurar correctamente las cookies de sesión.

## 5. Roles oficiales

```text
ROLE_ADMIN
ROLE_EMPRENDEDOR
ROLE_CLIENTE
```

### Permisos principales

| Operación | Público | Cliente | Emprendedor | Admin |
|---|---|---|---|---|
| Consultar emprendimientos visibles | Sí | Sí | Sí | Sí |
| Consultar publicaciones visibles | Sí | Sí | Sí | Sí |
| Crear pedidos / checkout | No | Sí | No | No |
| Listar pedidos propios | No | Sí | Sí, recibidos | No en v1 |
| Consultar un pedido | No | Propio | De su negocio | Sí |
| Cambiar estado de pedido | No | No | De su negocio | No en v1 |

Los permisos deben validarse en backend y no solo en la interfaz.

## 6. Autenticación REST

### POST /auth/login

Iniciar sesión mediante las credenciales existentes.

**Público.**

Solicitud:

```json
{
  "correo": "cliente@ejemplo.com",
  "contrasena": "contrasena-del-usuario"
}
```

Respuesta exitosa:

```http
200 OK
Content-Type: application/json
```

```json
{
  "idUsuario": 1,
  "nombre": "Cliente",
  "rol": "ROLE_CLIENTE",
  "csrfToken": "token-generado-por-el-servidor"
}
```

El backend crea una nueva sesión y renueva su identificador para evitar fijación de sesión.

Errores:

- `400 Bad Request`: estructura incompleta o inválida.
- `401 Unauthorized`: credenciales incorrectas o cuenta no disponible.
- `415 Unsupported Media Type`: tipo de contenido no admitido.

Nunca retornar contraseña ni hash.

### GET /auth/me

Consultar la identidad autenticada y obtener el token CSRF de la sesión.

**Requiere sesión válida.**

Respuesta:

```http
200 OK
```

```json
{
  "idUsuario": 1,
  "nombre": "Cliente",
  "rol": "ROLE_CLIENTE",
  "csrfToken": "token-de-la-sesion"
}
```

Errores:

- `401 Unauthorized`: no existe una sesión válida.
- `403 Forbidden`: cuenta desactivada o no habilitada.

### POST /auth/logout

Finalizar la sesión del usuario.

**Requiere sesión válida y token CSRF.**

Respuesta:

```http
204 No Content
```

Errores:

- `401 Unauthorized`.
- `403 Forbidden`: token CSRF incorrecto o ausente.

## 7. Emprendimientos

Los recursos de esta sección son públicos y solo muestran negocios visibles mediante los Services existentes. No requieren autenticación.

### GET /emprendimientos

Listar emprendimientos activos y visibles.

Respuesta: `200 OK`

```json
[
  {
    "id": 1,
    "nombre": "Panadería Ruiz",
    "descripcion": "Pan artesanal y repostería preparada diariamente."
  }
]
```

Si no existen resultados, devuelve `200 OK` con `[]`.

### GET /emprendimientos/{id}

Consultar un emprendimiento visible por ID.

Respuesta: `200 OK` con un objeto EmprendimientoDTO.

Errores:

- `400 Bad Request`: identificador inválido.
- `404 Not Found`: emprendimiento inexistente o no visible.

### GET /emprendimientos/{id}/publicaciones

Listar las publicaciones visibles de un emprendimiento.

Respuesta: `200 OK` con un arreglo de objetos PublicacionDTO.

Si el emprendimiento existe, pero no tiene publicaciones visibles, devuelve `200 OK` con `[]`.

Errores:

- `400 Bad Request`: identificador inválido.
- `404 Not Found`: emprendimiento inexistente o no visible.

La consulta utiliza el filtro por emprendimiento desde la capa de persistencia, conservando las reglas de visibilidad del servicio.

## 8. Publicaciones

Los endpoints del catálogo son públicos y únicamente exponen publicaciones visibles conforme a PublicacionService.

### GET /publicaciones

Listar publicaciones visibles.

Filtros opcionales:

| Parámetro | Tipo | Descripción |
|---|---|---|
| texto | String | Búsqueda parcial por nombre o descripción. |
| categoria | Integer | Identificador positivo de categoría. |
| emprendimiento | Integer | Identificador positivo de emprendimiento. |

Reglas de búsqueda:

- No distingue entre mayúsculas y minúsculas.
- No distingue acentos.
- Elimina espacios al inicio y al final del texto.
- Permite un máximo de 150 caracteres.
- Los filtros pueden utilizarse individualmente o combinarse.
- Los filtros combinados deben cumplirse simultáneamente.
- Un texto vacío no restringe los resultados.
- Los identificadores deben estar entre 1 y 2147483647.
- Los filtros inválidos devuelven HTTP 400 en JSON.

Ejemplos:

```http
GET /publicaciones
GET /publicaciones?texto=pan
GET /publicaciones?texto=DISENO
GET /publicaciones?categoria=1
GET /publicaciones?emprendimiento=1
GET /publicaciones?categoria=1&emprendimiento=1&texto=pan
```

Respuesta: `200 OK`

```json
[
  {
    "emprendimientoId": 1,
    "id": 1,
    "precio": 2.50,
    "stock": 40,
    "titulo": "Pan francés (docena)"
  }
]
```

Para publicaciones de tipo SERVICIO, el stock puede representarse como 0 según las reglas de dominio.

Si no existen coincidencias, devuelve `200 OK` con:

```json
[]
```

### GET /publicaciones/{id}

Consultar una publicación visible por identificador.

Respuesta: `200 OK` con un objeto PublicacionDTO.

Errores:

- `400 Bad Request`: identificador inválido.
- `404 Not Found`: publicación inexistente o no visible.

### 8.1 Reglas de visibilidad

Una publicación es visible cuando:

- La publicación está activa.
- Su categoría está activa.
- Su emprendimiento está activo.
- El propietario del emprendimiento está activo.

Estas condiciones se mantienen tanto en los listados como en las consultas individuales.

### 8.2 Optimización de consultas

PublicacionService incorpora el método:

```java
listarActivas(Integer idCategoria, Integer idEmprendimiento)
```

El servicio selecciona la consulta DAO correspondiente:

- Sin filtros de ID: listarTodos().
- Con categoría: listarPorCategoria().
- Con emprendimiento: listarPorEmprendimiento().
- Con ambos filtros: listarPorEmprendimiento() y filtrado adicional por categoría.

La búsqueda por texto se realiza sobre los resultados mediante normalización Unicode.

Esta implementación evita recuperar todas las publicaciones cuando existe un filtro de categoría o emprendimiento, reutilizando los DAO existentes. No se realizaron mediciones comparativas de rendimiento.

### 8.3 Seguridad del catálogo

Los endpoints implementados permiten consultas públicas GET.

Las reglas de acceso también reconocen HEAD como método de lectura.

No existen operaciones REST de creación, modificación o eliminación de publicaciones en estos endpoints públicos.

Los identificadores inválidos se validan en los Resources y devuelven HTTP 400, en lugar de solicitar autenticación incorrectamente.

Las operaciones privadas de otros módulos mantienen sus requisitos de autenticación, autorización y protección CSRF.

El ajuste de RouteRules debe revisarse con el responsable de seguridad antes de integrar la rama.


## 9. Pedidos

Estos endpoints requieren autenticación.

Los pedidos mantienen la regla:

```text
1 Pedido → 1 Emprendimiento
```

Un checkout puede contener publicaciones de distintos negocios y generar varios pedidos.

### GET /pedidos

Listar pedidos accesibles al usuario autenticado.

- `ROLE_CLIENTE`: sus pedidos.
- `ROLE_EMPRENDEDOR`: pedidos recibidos por su negocio.
- `ROLE_ADMIN`: no se implementa listado general en v1.

Se utilizarán los métodos existentes:

```java
PedidoService.listarPorCliente(idCliente)
PedidoService.listarRecibidos(idEmprendedor)
```

Respuesta:

```http
200 OK
```

```json
[
  {
    "idPedido": 100,
    "idEmprendimiento": 10,
    "nombreEmprendimiento": "Tienda Ejemplo",
    "estado": "PENDIENTE",
    "total": 11.00,
    "fechaPedido": "2026-10-20T18:30:00"
  }
]
```

Errores:

- `401 Unauthorized`.
- `403 Forbidden`: rol no autorizado.

### GET /pedidos/{id}

Obtener detalle de un pedido permitido.

El backend utilizará:

```java
PedidoService.buscarVisibleParaUsuario(
    idPedido,
    idUsuarioAutenticado
)
```

Respuesta:

```http
200 OK
```

```json
{
  "idPedido": 100,
  "idEmprendimiento": 10,
  "nombreEmprendimiento": "Tienda Ejemplo",
  "estado": "PENDIENTE",
  "total": 11.00,
  "direccionEntrega": "Dirección registrada en la compra",
  "observaciones": null,
  "fechaPedido": "2026-10-20T18:30:00",
  "fechaCompletado": null,
  "detalles": [
    {
      "idPublicacion": 25,
      "nombrePublicacion": "Café artesanal",
      "cantidad": 2,
      "precioUnitario": 5.50,
      "subtotal": 11.00
    }
  ]
}
```

Errores:

- `400 Bad Request`: ID inválido.
- `401 Unauthorized`.
- `404 Not Found`: pedido inexistente o no visible para el usuario.

No revelar información sobre pedidos de terceros.

### POST /pedidos/checkout

Crear uno o más pedidos a partir de las publicaciones seleccionadas.

**Únicamente `ROLE_CLIENTE`.**

Solicitud:

```json
{
  "items": [
    {
      "idPublicacion": 25,
      "cantidad": 2
    }
  ],
  "direccionEntrega": "San Salvador, dirección de ejemplo",
  "observaciones": "Entregar por la tarde"
}
```

El ID del cliente **no** se recibe desde el JSON.

El backend obtiene el usuario desde la sesión y delega en:

```java
PedidoService.crearDesdeCarrito(
    idCliente,
    idsPublicacion,
    cantidades,
    direccionEntrega,
    observaciones
)
```

Respuesta:

```http
204 No Content
```

**Justificación:** el Service actual realiza la operación sin retornar IDs de pedidos creados. `204` permite respetar su interfaz sin duplicar persistencia ni inventar identificadores.

Para consultar los pedidos generados, el cliente puede invocar posteriormente:

```http
GET /pedidos
```

Errores:

- `400 Bad Request`: estructura inválida, cantidades incorrectas o dirección ausente.
- `401 Unauthorized`.
- `403 Forbidden`: rol incorrecto o token CSRF inválido.
- `404 Not Found`: publicación no disponible según el contrato de visibilidad.
- `409 Conflict`: stock insuficiente o conflicto de negocio.

### PUT /pedidos/{id}/estado

Actualizar estado de un pedido propio del negocio.

**Únicamente `ROLE_EMPRENDEDOR`.**

Solicitud:

```json
{
  "estado": "CONFIRMADO"
}
```

El backend delega en:

```java
PedidoService.actualizarEstado(
    idEmprendedor,
    idPedido,
    nuevoEstado
)
```

Respuesta:

```http
204 No Content
```

Estados válidos:

```text
PENDIENTE
CONFIRMADO
EN_PROCESO
COMPLETADO
CANCELADO
```

Transiciones permitidas:

```text
PENDIENTE → CONFIRMADO
PENDIENTE → CANCELADO

CONFIRMADO → EN_PROCESO
CONFIRMADO → CANCELADO

EN_PROCESO → COMPLETADO
EN_PROCESO → CANCELADO
```

Errores:

- `400 Bad Request`: ID o estado inválido.
- `401 Unauthorized`.
- `403 Forbidden`: rol incorrecto o token CSRF inválido.
- `404 Not Found`: pedido inexistente o ajeno.
- `409 Conflict`: transición no permitida.

La cancelación debe preservar las reglas existentes de restauración de stock.

## 10. Respuestas de error

Todos los errores REST controlados utilizarán la misma estructura:

```json
{
  "status": 404,
  "error": "Not Found",
  "message": "Recurso no encontrado"
}
```

Campos obligatorios:

| Campo | Tipo | Descripción |
|---|---|---|
| `status` | integer | Código HTTP |
| `error` | string | Nombre del estado HTTP |
| `message` | string | Mensaje seguro para el consumidor |

Códigos principales:

| Estado | Significado |
|---|---|
| 400 | Solicitud o datos inválidos |
| 401 | Usuario no autenticado o credenciales inválidas |
| 403 | Usuario sin permiso o protección CSRF rechazada |
| 404 | Recurso inexistente o no visible |
| 405 | Método HTTP no permitido |
| 409 | Conflicto de negocio |
| 415 | Tipo de contenido no soportado |
| 500 | Error interno inesperado |

No retornar stack traces, consultas SQL, contraseñas ni mensajes de infraestructura.

Las excepciones existentes de los Services no siempre distinguen entre validaciones, permisos y conflictos: **no convertir todas las `IllegalArgumentException` automáticamente en el mismo código HTTP**.

Cada Resource debe clasificar las condiciones conocidas de acuerdo con este contrato. Los errores inesperados deben registrarse internamente y devolver un mensaje genérico.

## 11. DTO acordados

| DTO | Contenido |
|---|---|
| `EmprendimientoDTO` | Datos públicos de negocio definidos en sección 7 |
| `PublicacionDTO` | Datos públicos de publicación definidos en sección 8 |
| `CrearPedidoDTO` | `items`, `direccionEntrega`, `observaciones` |
| `PedidoDTO` | Resumen del pedido definido en sección 9 |
| `DetallePedidoDTO` | Información de línea de pedido; puede formar parte de la respuesta detallada |
| `ApiErrorDTO` | `status`, `error`, `message` |

Las estructuras JSON son el contrato. La organización interna de clases Java puede incluir DTO auxiliares cuando se necesiten.

Los datos de plan y comisión deben preservarse en la persistencia histórica. No deben exponerse al consumidor sin una necesidad autorizada y una regla de visibilidad definida.

## 12. Resumen de endpoints

| Método | Ruta | Acceso | Éxito |
|---|---|---|---|
| GET | `/health` | Público | 200 |
| POST | `/auth/login` | Público | 200 |
| GET | `/auth/me` | Autenticado | 200 |
| POST | `/auth/logout` | Autenticado | 204 |
| GET | `/emprendimientos` | Público | 200 |
| GET | `/emprendimientos/{id}` | Público | 200 |
| GET | `/emprendimientos/{id}/publicaciones` | Público | 200 |
| GET | `/publicaciones` | Público | 200 |
| GET | `/publicaciones/{id}` | Público | 200 |
| GET | `/pedidos` | Cliente / Emprendedor | 200 |
| GET | `/pedidos/{id}` | Usuario autorizado | 200 |
| POST | `/pedidos/checkout` | Cliente | 204 |
| PUT | `/pedidos/{id}/estado` | Emprendedor propietario | 204 |

## 13. Ejemplo de consumo

Iniciar sesión:

```javascript
const respuesta = await fetch("/emprendelink/api/v1/auth/login", {
  method: "POST",
  credentials: "same-origin",
  headers: {
    "Content-Type": "application/json"
  },
  body: JSON.stringify({
    correo: "cliente@ejemplo.com",
    contrasena: "contrasena-del-usuario"
  })
});

const sesion = await respuesta.json();

if (!respuesta.ok) {
  throw new Error(sesion.message ?? "No se pudo iniciar sesión");
}

const csrfToken = sesion.csrfToken;
```

Consulta pública:

```javascript
const respuesta = await fetch(
  "/emprendelink/api/v1/publicaciones"
);

const publicaciones = await respuesta.json();
```

Ejemplo de checkout autenticado:

```javascript
const respuesta = await fetch(
  "/emprendelink/api/v1/pedidos/checkout",
  {
    method: "POST",
    credentials: "same-origin",
    headers: {
      "Content-Type": "application/json",
      "X-CSRF-Token": csrfToken
    },
    body: JSON.stringify({
      items: [
        { idPublicacion: 25, cantidad: 2 }
      ],
      direccionEntrega: "Dirección de entrega",
      observaciones: null
    })
  }
);

if (respuesta.status === 204) {
  // Operación completada correctamente.
} else {
  const error = await respuesta.json();
  throw new Error(error.message);
}
```

Estos ejemplos suponen que el cliente se sirve desde el mismo origen de la aplicación.

## 14. Pruebas obligatorias

Los responsables de cada módulo deben comprobar:

- Respuestas JSON y códigos HTTP.
- IDs y filtros válidos e inválidos.
- Colecciones vacías.
- Recursos inexistentes.
- Solicitudes sin autenticación.
- Usuarios inactivos.
- Usuarios con rol incorrecto.
- Acceso a pedidos ajenos.
- Tokens CSRF ausentes e incorrectos.
- Stock insuficiente.
- Transiciones de pedido inválidas.
- Ausencia de datos sensibles.
- Regresión de las funcionalidades JSF existentes.

El responsable de QA consolidará la colección y matriz de pruebas, pero cada desarrollador prueba inicialmente su módulo.

## 15. Responsabilidades de implementación

- Integrante 1: contrato, autenticación, seguridad y manejo compartido de errores.
- Integrante 2: emprendimientos y publicaciones.
- Integrante 3: pedidos y checkout.
- Integrante 4: cliente consumidor.
- Integrante 5: QA, documentación de ejecución y evidencias.

No modificar Resources ajenos sin coordinación previa.

## 16. Estado del proyecto

Los endpoints de autenticación, emprendimientos, publicaciones, pedidos y health, así como el cliente consumidor, están presentes en el código de Sprint III. Sprint IV centraliza acceso y errores con Spring Context. El estado de pruebas y defectos debe validarse y consolidarse con QA; no confundir implementación con aprobación de regresión.


## 17. Verificación del catálogo — Sprint IV

Responsable: Integrante 2 — API REST y Catálogo.

Fecha de verificación: 29 de noviembre de 2026.

### 17.1 Entorno de pruebas

- Java 25.
- Eclipse GlassFish 8.0.4.
- MySQL 8.4.
- Maven.
- JUnit 5.
- URL local: http://localhost:8081/emprendelink/api/v1

### 17.2 Pruebas automatizadas

Se ejecutó el ciclo completo de Maven mediante:

```bash
mvn -B clean verify
```

Resultado:

```text
Tests run: 126, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Pruebas incorporadas por el Integrante 2:

| Clase | Pruebas | Aprobadas |
|---|---:|---:|
| CatalogoResourceTest | 23 | 23 |
| CatalogoRouteRulesTest | 10 | 10 |
| PublicacionCatalogoServiceTest | 14 | 14 |
| Total | 47 | 47 |

El proyecto contaba inicialmente con 79 pruebas automatizadas. Después de las mejoras del catálogo, el total asciende a 126 pruebas aprobadas.

Las pruebas unitarias utilizan servicios y DAO simulados cuando corresponde, sin modificar los datos de la base de datos.

### 17.3 Pruebas funcionales en GlassFish

| Caso verificado | HTTP esperado | HTTP obtenido | Resultado |
|---|---:|---:|---|
| Estado de la API | 200 | 200 | Aprobado |
| Listado de emprendimientos | 200 | 200 | Aprobado |
| Listado de publicaciones | 200 | 200 | Aprobado |
| Publicación inexistente | 404 | 404 | Aprobado |
| Ruta REST inexistente | 404 | 404 | Aprobado |
| Búsqueda por texto pan | 200 | 200 | Aprobado |
| Búsqueda por texto DISENO | 200 | 200 | Aprobado |
| Filtro por emprendimiento | 200 | 200 | Aprobado |
| Filtro por texto y emprendimiento | 200 | 200 | Aprobado |
| Búsqueda sin coincidencias | 200 | 200 | Aprobado |
| Filtro de categoría inválido | 400 | 400 | Aprobado |
| Publicación con ID alfabético | 400 | 400 | Aprobado tras corrección |
| Publicaciones de emprendimiento existente | 200 | 200 | Aprobado |
| Publicaciones de emprendimiento inexistente | 404 | 404 | Aprobado |
| Emprendimiento con ID alfabético | 400 | 400 | Aprobado |
| Publicaciones de emprendimiento con ID alfabético | 400 | 400 | Aprobado |
| Pedidos sin autenticación | 401 | 401 | Aprobado |
| Detalle de publicación existente | 200 | 200 | Aprobado |
| Filtro por categoría | 200 | 200 | Aprobado |
| Combinación de tres filtros | 200 | 200 | Aprobado |
| Identificador cero | 400 | 400 | Aprobado |
| Identificador negativo | 400 | 400 | Aprobado |
| Identificador fuera de rango | 400 | 400 | Aprobado |
| Método DELETE no implementado | 405 | 405 | Aprobado |

Total: 24 casos funcionales verificados satisfactoriamente, incluyendo la repetición del caso corregido.

Las respuestas verificadas utilizaron application/json.

### 17.4 Correcciones implementadas

- Verificación de respuestas HTTP 404 en JSON mediante el manejo centralizado de errores.
- Corrección de la búsqueda por texto, incluyendo mayúsculas, minúsculas y acentos.
- Optimización de consultas por categoría y emprendimiento.
- Validación de identificadores y filtros.
- Corrección del HTTP 401 incorrecto para identificadores inválidos del catálogo.
- Conservación de las reglas de visibilidad y del contrato JSON utilizado por el cliente consumidor.
- Incorporación de 47 pruebas automatizadas.

### 17.5 Ejemplo de respuesta de error verificada

Solicitud:

```http
GET /publicaciones/abc
```

Respuesta:

```http
400 Bad Request
Content-Type: application/json
```

```json
{
  "error": "Bad Request",
  "message": "El identificador de publicación debe ser un entero positivo.",
  "status": 400
}
```

### 17.6 Estado de entrega

Las correcciones del catálogo y las pruebas descritas fueron verificadas localmente.

El cierre formal de los defectos DEF-001 y DEF-002, la revisión del ajuste de seguridad y la regresión integral del sistema deben coordinarse con los responsables de seguridad y QA.
