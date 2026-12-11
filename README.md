# ArenaDesk — Sistema de Gestión de Balneario

**ArenaDesk** es una aplicación web full-stack para administrar un balneario: reservas de carpas, sombrillas y cocheras, cobros en el mostrador, clientes, empleados y pedidos gastronómicos, con pago online por Mercado Pago.

**Versión:** 1.1.0

**Documentación para usuarios:** [manual de uso por rol](manual/README.md) · **Modelo de datos:** [DER](diagramas/der.md)

---

## Cambios respecto de v1.0.0

* **Solicitudes de clientes:** reactivación de una cuenta dada de baja, cambio de DNI con fotos del documento y cancelación de una reserva pagada, que revisa el personal en *Solicitudes*.
* **Pedidos gastronómicos completos:** pantallas de cliente, mozo, cocina (con estado por producto), reparto y caja, cobro en efectivo o con posnet, pedido para llevar y cierre del día.
* **Mercado Pago:** pago online o en el balneario al reservar, avisos de pago firmados, pagos que no se aplican registrados para devolver, anulación de cobros y pantalla de pagos con filtros.
* **Imágenes con Cloudinary:** foto de productos, galería y portada del balneario, y mapa con zoom al elegir recursos.
* **Cuentas y seguridad:** recuperación de usuario, límite de intentos en el login, corte inmediato de sesiones al dar de baja o cambiar de estado a un empleado, rutas públicas cerradas por defecto y Swagger apagado.
* **Configuración y despliegue:** temporada y descuento por efectivo editables, y todo el sistema con Docker Compose y nginx.

Una base creada con v1.0.0 necesita unos pasos de SQL antes de usar esta versión: ver [Actualizar una base de v1.0.0](#actualizar-una-base-de-v100).

---

## Propósito del Proyecto

Reunir en un solo lugar la operación diaria del personal y la experiencia de los clientes: reservar, pagar y pedir comida desde la carpa, con disponibilidad en tiempo real, tarifas por período y registro de quién hizo cada operación.

---

## Funcionalidades

| Módulo | Funcionalidades |
| :--- | :--- |
| **Cuentas y Sesión** | Registro de clientes, inicio y cierre de sesión con JWT, recuperación de contraseña y de usuario por mail, límite de intentos y gestión de la cuenta propia. |
| **Solicitudes de Clientes** | Reactivación de una cuenta dada de baja, cambio de DNI con fotos del documento y cancelación de una reserva pagada, con revisión del personal. |
| **Roles y Permisos** | Control de acceso para *Administrador*, *Gerente*, *Administración*, *Carpero*, *Cajero*, *Mozo*, *Cocinero*, *Repartidor* y *Cliente*. |
| **Recursos** | Catálogo de carpas, sombrillas y cocheras; consulta de disponibilidad; ABM, baja lógica y carga masiva. |
| **Tarifas** | Precios por recurso y modalidad (*día, quincena, mes y temporada*), consulta y ajuste masivo con vista previa. |
| **Reservas** | Reserva web con pago online o en el balneario, carga en el mostrador, confirmación, rechazo, cancelación (con aviso del plazo antes de reservar), vencimiento automático y finalización. |
| **Cobros** | Cobro en el mostrador en efectivo (con descuento configurable), con tarjeta o con Mercado Pago (posnet); anulación con motivo y comprobante interno. |
| **Pagos Online** | Mercado Pago para reservas y pedidos, con avisos de pago firmados, pantalla de pagos y registro de las devoluciones, que se hacen a mano. |
| **Pedidos Gastronómicos** | Pedido online desde la carpa o sombrilla, cuenta de mesa, pedido para llevar, cocina con estado por producto, reparto, cobro y cierre del día. Cada rol tiene su pantalla: cliente, mozo, cocinero, repartidor y cajero. |
| **Productos** | Menú con foto, categoría y precio; cada producto está disponible o agotado. |
| **Galería y Mapa** | Fotos del balneario en el inicio y mapa con zoom para ubicar las carpas al reservar. |
| **Clientes** | Listado, búsqueda por DNI, ficha e historial, alta, modificación, baja lógica y reactivación. |
| **Empleados** | ABM de personal, asignación de roles, cambios de estado, baja lógica y jerarquía de permisos. |
| **Configuración** | Temporada y descuento por efectivo. |
| **Mails** | Avisos de reservas, pagos, pedidos, devoluciones, cuentas y solicitudes. |
| **Auditoría** | Historial de acciones sobre reservas, clientes y empleados (quién, cuándo y detalle). |

La aplicación es web y responsive; no hay aplicaciones móviles nativas.

### Mejoras futuras
* Pantallas de administración de canchas, piletas y mesas (hoy se gestionan solo por la API).
* Migraciones de la base versionadas con Flyway.
* Renovación automática de la sesión en el frontend y token en una cookie `httpOnly`.
* Límite de solicitudes también en el registro, la renovación de sesión y el restablecimiento de contraseña.
* Devolución automática por la API de Mercado Pago (hoy se hace a mano y se registra).
* Paginación de todos los listados.

---

## Arquitectura General

ArenaDesk implementa una arquitectura **Cliente-Servidor** desacoplada:

* **Frontend (Angular 22):** Presenta la interfaz de usuario, gestiona la navegación, valida formularios y consume la API mediante HTTP/JSON.
* **Backend (Spring Boot):** Expone endpoints REST bajo `/api/v1`, aplica reglas de negocio, valida entradas y controla seguridad mediante JWT (`Authorization: Bearer <token>`).
* **Base de Datos (MySQL):** Persistencia relacional administrada vía Spring Data JPA / Hibernate.
* **Servicios externos:** Mercado Pago (pagos), Brevo (mails por SMTP) y Cloudinary (imágenes).

### Estructura del Repositorio

```text
GestionBalneario/
├── Backend/            # API REST (Java / Spring Boot)
├── Frontend/           # Aplicación web SPA (Angular 22)
├── manual/             # Manual de uso por rol (índice en manual/README.md)
├── diagramas/          # DER actual en Mermaid (diagramas/der.md)
├── DER.pdf             # DER anterior: no refleja el modelo actual
├── Balneario  endpoints.postman_collection.json  # Colección de Postman para pruebas manuales
├── docker-compose.yml  # Base de datos, backend y frontend
├── package.json        # Dependencias de Cloudinary que la aplicación no usa
└── .envExample         # Modelo de las variables de entorno
```

La documentación interna (`docs/`) no se versiona: no viene al clonar el repositorio.

---

## Tecnologías y Herramientas

### Frontend
* **Angular 22** (Componentes standalone, Signals y Signal Forms)
* **TypeScript, HTML5 y CSS3**
* **Angular Material**
* **Vitest** (tests)

### Backend
* **Java 21** & **Spring Boot 4**
* **Spring Web** (API REST)
* **Spring Security & JWT** (Autenticación y autorización por roles)
* **Spring Data JPA / Hibernate** (ORM)
* **Spring Validation**
* **SDK de Mercado Pago** y **Cloudinary**
* **SpringDoc OpenAPI / Swagger** (Documentación interactiva)
* **JUnit 5 y Mockito** (tests)

### Base de Datos e Infraestructura
* **MySQL 8** (Motor relacional)
* **Docker & Docker Compose**
* **Git & GitHub**

---

## Roles y Permisos

Los permisos efectivos se validan en el backend para cada operación:

| Perfil | Permisos y Alcance |
| :--- | :--- |
| **Visitante** | Inicio, galería, mapa, catálogo de recursos, menú de productos, registro y login. |
| **Cliente** | Reservas propias (con pago online o en el balneario), cancelación hasta 48 h antes (si está pagada, la solicita), pedidos a su carpa o sombrilla, comprobantes, devoluciones, perfil y solicitudes de cuenta. |
| **Carpero** | Consulta de reservas (solo lectura, sin modificación). |
| **Cajero** | Pedidos: mesas, para llevar, reparto, cobro, tickets, cancelación de pedidos (también pagados) y cierre del día. Ve los pagos de pedidos. |
| **Mozo** | Mesas: abre la cuenta, agrega y quita productos, entrega, cierra y cobra. |
| **Cocinero** | Pedidos en cocina: los marca como preparando y listo. |
| **Repartidor** | Pedidos a carpas y sombrillas: los entrega y los cobra en efectivo o con posnet. No carga ni cancela pedidos. |
| **Administración** | Reservas, carga en el mostrador, cobros y anulaciones, clientes y solicitudes. Consulta recursos y tarifas. Ve los pagos de reservas. No opera pedidos ni empleados. |
| **Gerente** | Lo mismo que administración, más pedidos, productos, galería, mapa, todos los pagos, devoluciones y empleados de menor rango. |
| **Administrador** | Lo mismo que el gerente, más alta y edición de recursos, tarifas, carga masiva, sectores, temporada y descuento por efectivo, y empleados de cualquier rol (salvo modificar a otro administrador). |
| **Empleado** (`ROLE_EMPLEADO`) | Rol heredado: existe en el código y el `DataLoader` lo crea sin permisos, pero no se puede asignar al dar de alta un empleado y no habilita ninguna operación ni pantalla. |

---

## Reglas de Negocio Principales

* **Recursos y Tarifas:** Una cochera solo se reserva con una carpa o sombrilla que cubra sus fechas. Los ajustes masivos de tarifas requieren vista previa antes de confirmarse.
* **Reservas:** Deben estar dentro de la temporada vigente; no se permiten fechas pasadas ni superposición de períodos para un mismo recurso.
  * **Pago online:** hay 15 minutos para pagar; si no, la reserva se cancela.
  * **Pago en el balneario:** solo si la reserva empieza dentro de los próximos 2 días. Si nadie la cobra, pasa a `VENCIDA` al terminar el día de inicio.
  * **Cancelación:** el cliente puede cancelar hasta 48 horas antes del inicio. Si la reserva está pagada, la solicita y la revisa el personal; al aprobarse, se registra la devolución del total.
* **Cobros:** El cobro confirma la reserva que estaba pendiente. El descuento se aplica solo al efectivo. Para que el personal cancele una reserva cobrada, primero se anula el cobro con un motivo. El comprobante es interno y no fiscal.
* **Pedidos:** Un pedido online tiene 10 minutos para pagarse y entra a cocina recién al estar pagado. Las mesas se cobran con la cuenta cerrada.
* **Pagos que no se aplican:** Un segundo pago, uno que llega tarde o uno con un monto que no coincide no cambia la reserva ni el pedido: queda registrado para devolver a mano.
* **Bajas Lógicas:** Clientes, empleados y recursos usan baja lógica para conservar el historial.

---

## API REST & Documentación

El backend expone sus endpoints bajo el prefijo `/api/v1`. Con el servidor activo, la documentación completa y ejecutable está disponible en:

* **Swagger UI:** `http://localhost:8080/swagger-ui.html`. Está apagado por defecto: para verlo en desarrollo, agregar `SWAGGER_ENABLED=true` a la configuración de ejecución del backend. No activarlo en producción.

### Endpoints Principales de Referencia

| Módulo | Método y Ruta | Descripción |
| :--- | :--- | :--- |
| **Auth** | `POST /api/v1/auth/login` | Inicio de sesión y obtención de token JWT. |
| **Auth** | `POST /api/v1/auth/register` | Registro de nuevo cliente. |
| **Auth** | `POST /api/v1/auth/refresh` | Renovación de sesión mediante refresh token. |
| **Auth** | `POST /api/v1/auth/logout` | Cierre de sesión y revocación del token activo. |
| **Auth** | `POST /api/v1/auth/contrasenia-olvidada` | Mail para restablecer la contraseña. |
| **Auth** | `POST /api/v1/auth/resetear-contrasenia` | Nueva contraseña con el enlace del mail. |
| **Auth** | `POST /api/v1/auth/usuario-olvidado` | Mail con el nombre de usuario. |
| **Auth** | `POST /api/v1/auth/reactivacion` | Solicitud de reactivación de una cuenta dada de baja. |
| **Recursos** | `GET /api/v1/recursos/catalogo` | Consulta general del catálogo de recursos. |
| **Recursos** | `GET /api/v1/recursos/disponibles` | Consulta de disponibilidad por rango de fechas (requiere sesión). |
| **Recursos** | `POST /api/v1/recursos/lote` | Carga masiva de recursos. |
| **Reservas** | `POST /api/v1/reservas/checkout-online` | Reserva con pago online por Mercado Pago. |
| **Reservas** | `POST /api/v1/reservas/sin-pago` | Reserva web que se paga en el balneario. |
| **Reservas** | `POST /api/v1/reservas/presencial` | Reserva cargada en el mostrador. |
| **Cobros** | `POST /api/v1/reservas/{id}/cobro` | Cobro en el mostrador (efectivo, tarjeta o Mercado Pago con posnet). |
| **Cobros** | `PUT /api/v1/reservas/{id}/cobro/anular` | Anulación de cobro con motivo obligatorio. |
| **Pedidos** | `POST /api/v1/pedidos/lugar/online` | Pedido del cliente a su carpa o sombrilla. |
| **Pedidos** | `POST /api/v1/pedidos/lugar/presencial` | Pedido para llevar cargado por el cajero. |
| **Pedidos** | `POST /api/v1/pedidos/mesa` | Apertura de la cuenta de una mesa. |
| **Pagos** | `GET /api/v1/pagos` | Listado paginado de pagos con filtros. |
| **Pagos** | `GET /api/v1/pagos/a-devolver` | Pagos pendientes de devolver o ya devueltos. |
| **Pagos** | `POST /api/v1/public/webhooks/mercadopago` | Avisos de pago de Mercado Pago (firmados). |
| **Productos** | `GET /api/v1/productos/disponibles` | Menú público. |
| **Clientes** | `GET /api/v1/clientes/buscar?dni=` | Búsqueda de cliente por documento. |

### Rutas Públicas

Son las únicas que no piden sesión (`SecurityConfig`), con su método exacto. Todo lo demás requiere el token.

| Método | Rutas |
| :--- | :--- |
| `POST` | `/api/v1/auth/login`, `/api/v1/auth/register`, `/api/v1/auth/refresh`, `/api/v1/auth/contrasenia-olvidada`, `/api/v1/auth/resetear-contrasenia`, `/api/v1/auth/usuario-olvidado`, `/api/v1/auth/reactivacion` y `/api/v1/public/webhooks/mercadopago` (lo llama Mercado Pago; se valida la firma). |
| `GET` | `/api/v1/productos/disponibles`, `/api/v1/recursos/catalogo`, `/api/v1/temporada`, `/api/v1/galeria` y `/api/v1/mapa`. |

Con `SWAGGER_ENABLED=true` también se abren las rutas de Swagger (`/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`).

---

## Instalación y Ejecución

### Requisitos Previos
* **JDK 21** (las imágenes de Docker compilan con Amazon Corretto 21 y ejecutan con Eclipse Temurin 21)
* **Node.js 22 y npm** (la versión que usa el `Dockerfile` del frontend, `node:22-alpine`; si Angular 22 admite otras: a confirmar)
* **Docker con Docker Compose v2** (para la base de datos), o un **MySQL 8.0** propio (el compose usa `mysql:8.0`)
* Cuentas de **Mercado Pago** (credenciales de prueba), **Brevo** y **Cloudinary**

### Configuración Inicial
1. Copiar `.envExample` como `.env` en la raíz y completar los valores. Docker Compose lo lee; **Spring Boot no**: al ejecutar el backend por separado, las mismas variables van en la configuración de ejecución o en el entorno. El `.env` nunca se sube al repositorio.
2. `JWT_SECRET` tiene que ser aleatorio y de al menos 32 bytes (`openssl rand -base64 48`): con uno vacío, corto o de ejemplo el backend no arranca. Tampoco arranca sin las variables de Cloudinary.
3. En el primer arranque, el `DataLoader` crea roles, permisos, sectores, temporada, las mesas y la cuenta de administrador (`admin_supremo`), con la contraseña de `SEED_ADMIN_PASSWORD`, que es obligatoria: vacía o sin definir, el backend no arranca. `SEED_GERENTE_PASSWORD` es opcional: solo si tiene valor se crea también la cuenta de desarrollo `gerente_prueba`; en producción se deja vacía. No hay credenciales por defecto.

### Opción 1: Desarrollo (base en Docker, backend y frontend por separado)

**1. Base de datos (Puerto `3307`):**
```bash
docker compose up -d db
```
En este caso `DB_URL` apunta a `jdbc:mysql://localhost:3307/<DB_NAME>`.

**2. Backend (Puerto `8080`):**
```bash
cd Backend
# Linux / macOS
./mvnw spring-boot:run

# Windows
.\mvnw.cmd spring-boot:run
```

**3. Frontend (Puerto `4200`):**
```bash
cd Frontend
npm install
npm start
```

### Opción 2: Todo con Docker Compose

Levanta la base, el backend y el frontend con nginx. La única entrada es nginx, en `http://localhost:4200`: el backend no publica ningún puerto y la base solo responde en `127.0.0.1:3307`. El compose publica nginx como `4200:80` en **todas las interfaces** de la máquina, así que también se llega desde otros equipos de la red (`http://<ip-de-la-máquina>:4200`), si el firewall lo permite. No mezclar esta opción con un backend ejecutado por separado.

**Requisitos**
* Docker Desktop, o Docker Engine con Docker Compose v2. No hacen falta Java ni Node.
* Conexión a internet para compilar: se bajan dependencias y tipografías.
* Memoria: los contenedores pueden usar hasta 1,7 GB, y compilar necesita más. Con poca RAM, cerrar el IDE y `ng serve`, y compilar una imagen por vez.

**Variables**

Se cargan en el `.env` de la raíz (ver *Configuración Inicial*). Para Docker, además:

| Variable | Valor |
| :--- | :--- |
| `DB_USERNAME` | `root`: el compose no crea otro usuario. |
| `DB_PASSWORD` | Contraseña de ese usuario. MySQL la toma solo al crear la base. |
| `DB_URL` | No se usa: la URL la arma `docker-compose.yml`. |
| `FRONTEND_URL` | `http://localhost:4200`, o la URL pública. Es la base de los links de los mails. |
| `SEED_ADMIN_PASSWORD` | Obligatoria: vacía o sin definir, el backend no arranca. |
| `SWAGGER_ENABLED` | `false`. No dejarla vacía. |

Si un valor lleva el signo `$`, escribirlo entre comillas simples.

**Comandos**, desde la raíz del repositorio:

```bash
# Revisar la configuración. Siempre con --quiet: sin eso, muestra los secretos en pantalla
docker compose config --quiet

# Compilar, una imagen por vez
docker compose build backend
docker compose build frontend

# Levantar (la base, después el backend y al final nginx) y ver el estado
docker compose up -d
docker compose ps

# Ver los logs
docker compose logs -f backend

# Aplicar un cambio del .env en el backend
docker compose up -d backend

# Detener, sin borrar los datos
docker compose down
```

No usar `docker compose down -v`: borra la base de datos.

**Primer arranque**
1. Esperar a que los tres servicios figuren como `healthy`; puede tardar varios minutos. Si el backend se reinicia una y otra vez, el motivo está en su log.
2. Entrar a `http://localhost:4200` con el usuario `admin_supremo` y la contraseña de `SEED_ADMIN_PASSWORD`.
3. **Configurar la temporada** en *Configuración*. Una base nueva trae la temporada del 1/12/2027 al 15/4/2028, y solo se reserva dentro de la temporada vigente.
4. Cargar los recursos y sus tarifas, y crear los empleados.

Los datos quedan en el volumen `mysql_data`. La opción 1 usa el mismo volumen: las dos comparten la base.

**Webhook de Mercado Pago con un túnel**
1. Abrir el túnel hacia nginx: `ngrok http 127.0.0.1:4200`.
2. En el `.env`, poner la URL `https` del túnel, sin `/` final, en `MP_REDIRECT_URL` y `MP_WEBHOOK_URL`. Cargar `MP_WEBHOOK_SECRET` con la clave secreta de la aplicación de Mercado Pago.
3. Recrear el backend: `docker compose up -d backend`.
4. Probar el camino con un aviso sin firma:
   ```bash
   curl -i -X POST "https://<tu-tunel>/api/v1/public/webhooks/mercadopago?type=payment&data.id=1" -H "Content-Type: application/json" -d "{}"
   ```
   Tiene que responder `401`, y el log del backend tiene que mostrar `Webhook MP recibido` y `Webhook MP rechazado`.
5. Para un pago de prueba, entrar por la URL del túnel, no por `localhost`. Cerrar el túnel al terminar.

**Swagger**

En esta opción no se puede ver, aunque `SWAGGER_ENABLED` esté en `true`: nginx solo pasa `/api/` y el backend no publica puertos. Para usarlo, ejecutar el backend con la opción 1 y `SWAGGER_ENABLED=true` en su configuración de ejecución.

**HTTPS**

nginx sirve HTTP. En un servidor público hace falta un proxy con HTTPS adelante; en ese caso hay que indicarle a nginx que confíe en la IP que informa ese proxy (`set_real_ip_from`), porque si no todos los clientes comparten el límite de intentos por IP.

---

## Actualizar una base de v1.0.0

Una base nueva no necesita nada: Hibernate la crea completa. Una base que ya existía sí, porque `ddl-auto: update` agrega tablas y columnas, pero **no amplía** la lista de valores permitidos de una columna que ya existe. Si falta un valor nuevo, la operación que lo usa falla en la base (error 3819 o 1265) y se revierte entera.

El SQL completo está en `docs/sql-bases-existentes.md`, que es documentación interna y no se versiona: se le pide al equipo. Según el propio documento, la secuencia completa todavía no se probó contra una base real (a confirmar).

**Antes de empezar**
1. Hacer un backup y comprobar que se puede restaurar. En MySQL cada `ALTER` se confirma solo y no se puede deshacer.
2. Arrancar el backend una vez con esta versión, para que Hibernate cree las tablas y columnas nuevas, y detenerlo.
3. Revisar cada tabla con `SHOW CREATE TABLE <tabla>;`: el nombre de cada restricción `CHECK` puede ser otro. Si ya tiene la lista completa, saltear su paso; si el `CHECK` no existe, saltear su `DROP`.

**Pasos según la base**

| Tabla | Qué hace el paso | Base de v1.0.0 |
| :--- | :--- | :--- |
| `reserva_evento` (C.2) | Amplía las acciones que registra el historial de reservas (revisión de pagos, cobros registrados y anulados, finalización). | Necesario. |
| `cliente_evento` (G.2 y G.3) | Amplía las acciones del historial de clientes con la solicitud de reactivación, su rechazo, la solicitud de cambio de DNI y el DNI cambiado. | Necesario. |
| `solicitudes_cliente` (G.3 y ADR 0017) | Amplía los tipos de solicitud con la cancelación de reserva. | No hace falta: la tabla no existía en v1.0.0 y Hibernate la crea completa. Solo para bases creadas entre G.2 y la cancelación de reservas pagadas. |
| `pagos_a_devolver` (C.5 y C.6) | Amplía los motivos de devolución y completa filas anteriores. | No hace falta: la tabla no existía en v1.0.0. |
| `pago_reserva` (C.4) | Completa la hora y el responsable de los cobros online anteriores a la auditoría, tomando la fecha del primer ticket. | Opcional, solo si hay cobros online sin esos datos. |

Los pasos de G.3 y del ADR 0017:

```sql
-- cliente_evento (G.2 y G.3)
ALTER TABLE cliente_evento DROP CHECK cliente_evento_chk_1;
ALTER TABLE cliente_evento ADD CONSTRAINT cliente_evento_chk_1 CHECK (accion IN
  ('ALTA','DATOS_MODIFICADOS','BAJA','REACTIVADO','SOLICITUD_REACTIVACION',
   'SOLICITUD_RECHAZADA','SOLICITUD_CAMBIO_DNI','DNI_CAMBIADO'));

-- solicitudes_cliente (G.3 y ADR 0017), solo si la tabla existía antes del ADR 0017
ALTER TABLE solicitudes_cliente DROP CHECK solicitudes_cliente_chk_2;
ALTER TABLE solicitudes_cliente ADD CONSTRAINT solicitudes_cliente_chk_2
  CHECK (tipo IN ('REACTIVACION','CAMBIO_DNI','CANCELACION_RESERVA'));
```

Al terminar, repetir los `SHOW CREATE TABLE`, comparar las listas y arrancar el backend.

---

## Pruebas y Limitaciones Conocidas

* **Tests automáticos:** el backend se prueba con JUnit y Mockito, y el frontend con Vitest. No usan la base real ni llaman a Mercado Pago o Cloudinary. Casos declarados, por conteo estático al 11/12/2026: 613 en el backend y 473 en el frontend (458 `it` y 15 `it.each`). Los parametrizados cuentan una sola vez.
  ```bash
  # Backend, desde Backend/ (en Windows, .\mvnw.cmd test)
  ./mvnw test

  # Frontend, desde Frontend/
  npm test
  ```
* **Pruebas manuales:** la colección de Postman está en la raíz del repositorio; el plan de pruebas es parte de la documentación interna.
* **Esquema de BD:** Gestionado mediante `ddl-auto` de Hibernate (sin migraciones versionadas como Flyway/Liquibase).
* **Sesiones:** La baja de una cuenta o el cambio de estado de un empleado corta sus sesiones abiertas al instante. Cambiar la contraseña cierra todas las sesiones de la cuenta. Al vencer la sesión hay que volver a ingresar: el frontend no la renueva.
* **Mercado Pago:** Para probarlo en desarrollo hace falta una URL pública `https` (por ejemplo, un túnel con ngrok).
* **Paginación:** Solo la pantalla de pagos está paginada; otros listados traen todo y filtran en el navegador.

---

## Contexto Académico

Este proyecto fue desarrollado en el marco de la **Tecnicatura Universitaria en Programación (TUP)** en la **Universidad Tecnológica Nacional (UTN) – Facultad Regional Mar del Plata**, correspondiente a la materia **Programación IV**.

### Docentes
* **Quimey D'Agostino**
* **Nicanor Dondero**

### Autores
* **Facundo Ariel Angelini**
* **Francisco Carné**
