# DER de ArenaDesk (v1.1.0)

Diagrama entidad-relación del modelo actual, armado a partir de las entidades JPA del backend (`@Entity` en `Backend/src/main/java`) en la rama `feature/develop`. El esquema de la base lo crea Hibernate (`ddl-auto: update`), así que estas son las tablas que existen en una base nueva.

- **40 entidades** y un componente embebido (`DireccionEntity`, que se guarda como columnas de `empleados`).
- Los nombres son los **nombres reales de las tablas** (`@Table`). Algunos llevan mayúscula (`Recurso`, `Cocheras`, `Mesas`) porque así están declarados.
- **Columnas:** en los diagramas por módulo figuran las claves, el `public_id`, los estados y los datos que importan para el negocio, no todas. Los tipos están simplificados: `bigint`, `varchar`, `int`, `double`, `decimal`, `date`, `datetime`, `boolean`, `uuid`, `enum`, `blob`.
- **Claves:** `PK` primaria, `FK` foránea, `UK` única.
- **Herencia `JOINED`:** la tabla hija tiene la misma `id` que la madre, que es a la vez su PK y una FK hacia la madre. En los diagramas se dibuja con la relación "hereda".
- **Cardinalidad (notación Mermaid):** `||` exactamente uno, `|o` cero o uno, `}o` cero o muchos, `}|` uno o muchos.

Los diagramas se ven en GitHub, en GitLab y en editores con soporte de Mermaid (por ejemplo, VS Code con una extensión de vista previa).

## Índice

1. [Vista general](#1-vista-general)
2. [Usuarios, seguridad y personas](#2-usuarios-seguridad-y-personas)
3. [Recursos y reservas](#3-recursos-y-reservas)
4. [Pedidos](#4-pedidos)
5. [Pagos](#5-pagos)
6. [Tablas sin relaciones](#6-tablas-sin-relaciones)
7. [Entidades sin uso](#7-entidades-sin-uso)
8. [Valores de los estados](#8-valores-de-los-estados)
9. [Diferencias con DER.pdf](#9-diferencias-con-derpdf)

---

## 1. Vista general

Solo las entidades y relaciones principales, sin columnas. No incluye las tablas de seguridad (roles, permisos, tokens), la auditoría ni las entidades sin uso: están en los diagramas de cada módulo.

```mermaid
erDiagram
    usuarios ||--o| clientes : "es"
    usuarios ||--o| empleados : "es"
    usuarios ||--|| credenciales : "ingresa con"
    rol ||--o{ empleados : "función"
    sectores ||--o{ empleados : "trabaja en"
    sectores ||--o{ Recurso : "agrupa"
    Recurso ||--o{ precio_recursos : "tiene"
    clientes ||--o{ reservas : "hace"
    reservas ||--o{ reserva_recurso : ""
    Recurso ||--o{ reserva_recurso : ""
    clientes ||--o{ solicitudes_cliente : "pide"
    clientes |o--o{ pedidos : "hace"
    pedidos ||--o{ detalle_pedido : "contiene"
    productos ||--o{ detalle_pedido : "en"
    pedidos ||--o| pedido_lugar : "hereda"
    Recurso ||--o{ pedido_lugar : "lugar o mesa"
    pagos ||--o| pago_reserva : "hereda"
    pagos ||--o| pago_pedido_lugar : "hereda"
    reservas ||--o| pago_reserva : "se cobra con"
    pedido_lugar ||--o| pago_pedido_lugar : "se cobra con"
    pagos ||--o| tickets : "genera"
    pagos |o--o{ pagos_a_devolver : "a devolver"
```

---

## 2. Usuarios, seguridad y personas

Un **usuario** es la cuenta; se identifica como cliente o como empleado. La **credencial** guarda el nombre de usuario, la contraseña cifrada y los roles de seguridad (`roles`, `ROLE_*`). El **rol** de negocio de un empleado (`rol`, `EtipoRol`) es otra tabla. Las tablas `cliente_evento` y `empleado_evento` son la auditoría: `actor_id` es el empleado que hizo la acción (vacío si fue el propio cliente o el sistema).

```mermaid
erDiagram
    usuarios {
        bigint id PK
        uuid public_id UK
    }
    credenciales {
        bigint id PK
        bigint usuario_id FK, UK
        varchar nombre_usuario UK
        varchar contrasenia "cifrada"
        varchar refresh_token UK
        boolean enabled
        datetime sesiones_validas_desde
    }
    credencial_roles {
        bigint credencial_id PK, FK
        bigint roles_id PK, FK
    }
    roles {
        bigint id PK
        enum role UK "ROLE_*"
    }
    roles_permisos {
        bigint roles_id PK, FK
        bigint permisos_id PK, FK
    }
    permisos {
        bigint id PK
        enum nombre_permiso UK
    }
    password_reset_tokens {
        bigint id PK
        bigint credencial_id FK, UK
        varchar token UK
        datetime expiracion
        boolean usado
    }
    clientes {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK, UK
        int dni UK
        varchar nombre
        varchar apellido
        varchar email UK
        varchar telefono UK
        date fecha_alta
        boolean estado "activo o de baja"
    }
    empleados {
        bigint id PK
        uuid public_id UK
        bigint usuario_id FK, UK
        bigint rol_id FK
        bigint sector_id FK
        int dni UK
        varchar nombre
        varchar apellido
        varchar email UK
        varchar telefono
        varchar cuit
        double sueldo
        enum estado_empleado
        varchar calle "dirección embebida"
        int numero
        varchar ciudad
        varchar provincia
    }
    rol {
        bigint id PK
        uuid public_id UK
        enum tipo_rol "EtipoRol"
    }
    sectores {
        bigint id PK
        uuid public_id UK
        varchar nombre_sector UK
    }
    cliente_evento {
        bigint id PK
        uuid public_id UK
        bigint cliente_id FK
        bigint actor_id FK "empleado, opcional"
        enum accion
        varchar usuario
        datetime fecha
        varchar motivo
        varchar detalle
    }
    empleado_evento {
        bigint id PK
        uuid public_id UK
        bigint empleado_id FK
        bigint actor_id FK "empleado, opcional"
        enum accion
        varchar usuario
        datetime fecha
        varchar motivo
        varchar detalle
    }
    solicitudes_cliente {
        bigint id PK
        uuid public_id UK
        bigint cliente_id FK
        bigint revisor_id FK "empleado, opcional"
        bigint reserva_id FK "solo cancelación"
        enum tipo
        enum estado
        datetime fecha_solicitud
        datetime fecha_resolucion
        varchar comentario
        varchar motivo_rechazo
        int dni_solicitado "solo cambio de DNI"
        int dni_anterior
    }
    solicitud_fotos_dni {
        bigint id PK
        bigint solicitud_id FK
        enum lado "FRENTE o DORSO"
        varchar tipo_contenido
        int tamanio
        blob contenido "la imagen"
        datetime fecha_subida
    }

    usuarios ||--|| credenciales : "ingresa con"
    usuarios ||--o| clientes : "es"
    usuarios ||--o| empleados : "es"
    credenciales ||--o{ credencial_roles : ""
    roles ||--o{ credencial_roles : ""
    roles ||--o{ roles_permisos : ""
    permisos ||--o{ roles_permisos : ""
    credenciales ||--o| password_reset_tokens : "recupera con"
    rol ||--o{ empleados : "función"
    sectores ||--o{ empleados : "trabaja en"
    clientes ||--o{ cliente_evento : "historial"
    empleados |o--o{ cliente_evento : "actor"
    empleados ||--o{ empleado_evento : "historial"
    empleados |o--o{ empleado_evento : "actor"
    clientes ||--o{ solicitudes_cliente : "pide"
    empleados |o--o{ solicitudes_cliente : "revisa"
    solicitudes_cliente ||--o{ solicitud_fotos_dni : "adjunta"
```

- `usuarios` ↔ `credenciales`: el modelo lo trata como uno a uno; la FK está en `credenciales.usuario_id`.
- `solicitudes_cliente.reserva_id` apunta a `reservas` (sección 3) y solo se usa en la cancelación de una reserva pagada.
- Las fotos del DNI se guardan en la base y se borran al resolver la solicitud.

---

## 3. Recursos y reservas

`Recurso` es la tabla madre de carpas, sombrillas, cocheras, mesas, piletas y canchas. Una **reserva** puede incluir varios recursos (`reserva_recurso`). Los precios van por recurso, modalidad y vigencia.

```mermaid
erDiagram
    Recurso {
        bigint id PK
        uuid public_id UK
        bigint sector_id FK
        varchar nombre_recurso
        boolean recurso_activo "reservable"
    }
    carpas {
        bigint id PK, FK
        int numero_carpa UK
        int numero_pasillo
        int capacidad_carpa
    }
    sombrillas {
        bigint id PK, FK
        int numero_carpa UK "número de sombrilla"
        enum tamanio_carpa "tamaño"
    }
    Cocheras {
        bigint id PK, FK
        int numero_cochera UK
    }
    Mesas {
        bigint id PK, FK
        int numero_mesa UK "1 a 50"
        int capacidad_mesa
    }
    piletas {
        bigint id PK, FK
        boolean es_climatizada
        int tamanio
    }
    canchas {
        bigint id PK, FK
        enum tipo_cancha
        int capacidad
        boolean iluminacion
    }
    precio_recursos {
        bigint id PK
        uuid public_id UK
        bigint recurso_id FK
        enum modalidad
        double precio
        date fecha_vigencia
        date fecha_caducada
    }
    sectores {
        bigint id PK
        varchar nombre_sector UK
    }
    reservas {
        bigint id PK
        uuid public_id UK
        bigint cliente_id FK
        date fecha_inicio
        date fecha_fin
        enum modalidad
        enum estado_reserva
        double monto_total
        boolean reservado
        boolean requiere_revision
        date disponible_desde
        date disponible_hasta
        datetime fecha_creacion
    }
    reserva_recurso {
        bigint reserva_id FK
        bigint recurso_id FK
    }
    reserva_evento {
        bigint id PK
        uuid public_id UK
        bigint reserva_id FK
        bigint empleado_id FK "opcional"
        enum accion
        varchar usuario
        datetime fecha
        varchar motivo
        varchar detalle
    }
    configuracion_temporada {
        bigint id PK
        date inicio_temporada
        date fin_temporada
    }
    clientes {
        bigint id PK
        int dni UK
    }
    empleados {
        bigint id PK
    }

    sectores ||--o{ Recurso : "agrupa"
    Recurso ||--o| carpas : "hereda"
    Recurso ||--o| sombrillas : "hereda"
    Recurso ||--o| Cocheras : "hereda"
    Recurso ||--o| Mesas : "hereda"
    Recurso ||--o| piletas : "hereda"
    Recurso ||--o| canchas : "hereda"
    Recurso ||--o{ precio_recursos : "tiene"
    clientes ||--o{ reservas : "hace"
    reservas ||--|{ reserva_recurso : "incluye"
    Recurso ||--o{ reserva_recurso : "reservado en"
    reservas ||--o{ reserva_evento : "historial"
    empleados |o--o{ reserva_evento : "actor"
```

- `configuracion_temporada` no tiene relaciones: es una sola fila con las fechas de la temporada vigente.
- `reserva_recurso` no declara clave primaria propia en el mapeo (`@JoinTable` sobre una `List`).
- Las mesas son recursos (`Mesas`), no reservables, y se usan como lugar de los pedidos de mesa (sección 4).
- El cobro de una reserva está en `pago_reserva` (sección 5).

---

## 4. Pedidos

Un **pedido** tiene detalles (producto, cantidad, precio y estado de cocina). Todos los pedidos que se usan hoy son de tipo `pedido_lugar`: su `recurso_id` apunta a la carpa o sombrilla, o a la **mesa** en los pedidos de mesa. `pedido_mesa` existe pero no se usa (sección 7).

```mermaid
erDiagram
    pedidos {
        bigint id PK
        uuid public_id UK
        bigint cliente_id FK "opcional"
        date fecha_pedido
        datetime fecha_creacion
        enum tipo_pedido "CARPA, SOMBRILLA o MESA"
        enum estado_pedido "estado de pago"
        enum estado_cocina
    }
    pedido_lugar {
        bigint id PK, FK
        bigint recurso_id FK "carpa, sombrilla o mesa"
        datetime fecha_cierre_cuenta "mesas"
        boolean paga_al_entregar
    }
    pedido_mesa {
        bigint id PK, FK
        bigint mesa_id FK "SIN USO"
    }
    detalle_pedido {
        bigint id PK
        uuid public_id UK
        bigint pedido_id FK
        bigint producto_id FK
        int cantidad
        double precio "precio al pedir"
        enum estado_cocina
        datetime fecha_creacion
    }
    productos {
        bigint id PK
        uuid public_id UK
        varchar nombre UK
        double precio
        enum categoria
        boolean producto_disponible "disponible o agotado"
        varchar foto_url
        varchar foto_id_cloudinary
    }
    pedido_empleados {
        bigint pedido_id FK
        bigint empleado_id FK
    }
    entregas {
        bigint id PK
        uuid public_id UK
        bigint pedido_reserva_id FK, UK "SIN USO"
        bigint empleado_id FK
        boolean estado_entrega
    }
    Recurso {
        bigint id PK
    }
    Mesas {
        bigint id PK, FK
        int numero_mesa UK
    }
    clientes {
        bigint id PK
    }
    empleados {
        bigint id PK
    }

    clientes |o--o{ pedidos : "hace"
    pedidos ||--o{ detalle_pedido : "contiene"
    productos ||--o{ detalle_pedido : "pedido en"
    pedidos ||--o| pedido_lugar : "hereda"
    pedidos ||--o| pedido_mesa : "hereda (SIN USO)"
    Recurso ||--o{ pedido_lugar : "lugar"
    Mesas ||--o{ pedido_mesa : "SIN USO"
    pedidos ||--o{ pedido_empleados : "atendido por"
    empleados ||--o{ pedido_empleados : "atiende"
    pedido_lugar ||--o| entregas : "SIN USO"
    empleados ||--o{ entregas : "SIN USO"
```

- El estado de **pago** (`estado_pedido`) y el de **cocina** (`estado_cocina`) son columnas distintas. En la cocina se trabaja por detalle: cada `detalle_pedido` tiene su propio `estado_cocina`.
- `pedidos.cliente_id` es opcional: un pedido online siempre tiene cliente; uno para llevar puede no tenerlo.

---

## 5. Pagos

`pagos` es la tabla madre de los pagos de reservas, de pedidos de lugar y de pedidos de mesa (este último sin uso). El **ticket** es el comprobante interno de un pago. `pagos_a_devolver` registra lo que hay que devolver a mano y su devolución.

```mermaid
erDiagram
    pagos {
        bigint id PK
        uuid public_id UK
        double monto
        double descuento "porcentaje aplicado"
        enum estado
        enum metodo_pago
        date fecha_pago
        varchar payment_id_mp UK "pago de Mercado Pago aplicado"
    }
    pago_reserva {
        bigint id PK, FK
        bigint reserva_id FK, UK
        varchar preference_id_mp
        varchar cobrado_por
        datetime fecha_hora_cobro
    }
    pago_pedido_lugar {
        bigint id PK, FK
        bigint pedido_id FK, UK
        varchar preference_id_mp
        varchar link_pago_mp
    }
    pago_pedido_mesa {
        bigint id PK, FK
        bigint pedido_mesa_id FK, UK "SIN USO"
    }
    tickets {
        bigint id PK
        uuid public_id UK
        bigint pagos_id FK, UK
        bigint empleado_id FK "quien cobró, opcional"
        datetime fecha_ticket
        double total
    }
    pagos_a_devolver {
        bigint id PK
        uuid public_id UK
        bigint pago_id FK "opcional"
        bigint devuelto_por_empleado_id FK "opcional"
        varchar payment_id_mp UK
        decimal monto
        varchar moneda
        enum metodo_pago
        enum motivo
        enum estado "PENDIENTE o DEVUELTO"
        varchar detalle
        datetime fecha_registro
        date fecha_devolucion
        decimal monto_devuelto
        varchar motivo_devolucion
        varchar devuelto_por
        datetime fecha_registro_devolucion
    }
    configuracion_pago {
        bigint id PK
        double descuento_efectivo
    }
    reservas {
        bigint id PK
    }
    pedido_lugar {
        bigint id PK, FK
    }
    pedido_mesa {
        bigint id PK, FK
    }
    empleados {
        bigint id PK
    }

    pagos ||--o| pago_reserva : "hereda"
    pagos ||--o| pago_pedido_lugar : "hereda"
    pagos ||--o| pago_pedido_mesa : "hereda (SIN USO)"
    reservas ||--o| pago_reserva : "se cobra con"
    pedido_lugar ||--o| pago_pedido_lugar : "se cobra con"
    pedido_mesa ||--o| pago_pedido_mesa : "SIN USO"
    pagos ||--o| tickets : "genera"
    empleados |o--o{ tickets : "cobra"
    pagos |o--o{ pagos_a_devolver : "a devolver"
    empleados |o--o{ pagos_a_devolver : "registra la devolución"
```

- `pagos_a_devolver.pago_id` es opcional: un aviso de Mercado Pago que no corresponde a ningún pago del sistema (`REFERENCIA_NO_COINCIDE`) se registra sin pago.
- `configuracion_pago` no tiene relaciones: es una sola fila con el descuento por efectivo.

---

## 6. Tablas sin relaciones

```mermaid
erDiagram
    galeria_imagenes {
        bigint id PK
        uuid public_id UK
        varchar url
        varchar id_cloudinary
        varchar descripcion
        boolean portada
        datetime fecha_subida
    }
    mapa_balneario {
        bigint id PK
        varchar url
        varchar id_cloudinary
        varchar descripcion
        datetime fecha_subida
    }
    token_revocado {
        bigint id PK
        varchar token_hash UK
        datetime expira
    }
```

Además de estas tres, no tienen relaciones `configuracion_temporada` (sección 3) y `configuracion_pago` (sección 5).

---

## 7. Entidades sin uso

Existen en el código, Hibernate crea sus tablas, pero ningún flujo las llena. En los diagramas están marcadas `SIN USO`. Su eliminación está pendiente como deuda técnica.

| Entidad | Tabla | Por qué no se usa |
| :--- | :--- | :--- |
| `PedidoMesaEntity` | `pedido_mesa` | Los pedidos de mesa se guardan como `pedido_lugar` con la mesa (`Mesas`) como recurso. Ningún servicio crea un `pedido_mesa`. |
| `PagoPedidoMesaEntity` | `pago_pedido_mesa` | Solo se crearía para un `pedido_mesa`, que no existe. El código lo menciona en una rama a la que no se llega. |
| `EntregaEntity` | `entregas` | La entrega se registra con el estado del pedido y de cada detalle; nadie crea filas en `entregas`. |

---

## 8. Valores de los estados

| Columna | Valores |
| :--- | :--- |
| `reservas.estado_reserva` | `PENDIENTE`, `CONFIRMADA`, `CANCELADA`, `FINALIZADA`, `RECHAZADA`, `VENCIDA` |
| `reservas.modalidad`, `precio_recursos.modalidad` | `DIA`, `QUINCENA`, `MES`, `TEMPORADA` |
| `pedidos.estado_pedido` | `PENDIENTE_PAGO`, `CONFIRMADO`, `PREPARANDO`, `ENTREGADO`, `CANCELADO` |
| `pedidos.estado_cocina`, `detalle_pedido.estado_cocina` | `PENDIENTE`, `PREPARANDO`, `LISTO`, `ENTREGADO` |
| `pedidos.tipo_pedido` | `CARPA`, `SOMBRILLA`, `MESA` |
| `pagos.estado` | `PAGADO`, `PENDIENTE`, `EN_PROCESO`, `RECHAZADO`, `ANULADO` |
| `pagos.metodo_pago`, `pagos_a_devolver.metodo_pago` | `TARJETA`, `TRANSFERENCIA`, `EFECTIVO`, `MERCADO_PAGO` (el cobro presencial no acepta `TRANSFERENCIA`) |
| `pagos_a_devolver.motivo` | `SEGUNDO_PAGO`, `MONTO_NO_COINCIDE`, `REFERENCIA_NO_COINCIDE`, `PAGO_TARDIO`, `CANCELACION_PEDIDO_PAGADO`, `COBRO_RESERVA_ANULADO` |
| `pagos_a_devolver.estado` | `PENDIENTE`, `DEVUELTO` |
| `solicitudes_cliente.tipo` | `REACTIVACION`, `CAMBIO_DNI`, `CANCELACION_RESERVA` |
| `solicitudes_cliente.estado` | `PENDIENTE`, `APROBADA`, `RECHAZADA` |
| `empleados.estado_empleado` | `ACTIVO`, `INACTIVO`, `SUSPENDIDO`, `VACACIONES`, `LICENCIA` |
| `rol.tipo_rol` | `CARPERO`, `COCINERO`, `MOZO`, `CAJERO`, `GERENTE`, `REPARTIDOR`, `ADMINISTRATIVO`, `EMPLEADO`, `ADMINISTRADOR` |
| `roles.role` | `ROLE_ADMIN`, `ROLE_GERENTE`, `ROLE_CLIENTE`, `ROLE_EMPLEADO`, `ROLE_CAJERO`, `ROLE_MOZO`, `ROLE_REPARTIDOR`, `ROLE_ADMINISTRACION`, `ROLE_CARPERO`, `ROLE_COCINERO` |
| `reserva_evento.accion` | `CREADA`, `CONFIRMADA`, `RECHAZADA`, `CANCELADA`, `VENCIDA`, `COBRO_REGISTRADO`, `COBRO_ANULADO`, `FINALIZADA`, `REQUIERE_REVISION`, `REVISION_RESUELTA` |
| `cliente_evento.accion` | `ALTA`, `DATOS_MODIFICADOS`, `BAJA`, `REACTIVADO`, `SOLICITUD_REACTIVACION`, `SOLICITUD_RECHAZADA`, `SOLICITUD_CAMBIO_DNI`, `DNI_CAMBIADO` |
| `empleado_evento.accion` | `ALTA`, `DATOS_MODIFICADOS`, `ESTADO_CAMBIADO`, `BAJA`, `REACTIVADO` |
| `productos.categoria` | `BEBIDAS_FRIAS`, `BEBIDAS_CALIENTES`, `COMIDA_CALIENTE`, `COMIDA_FRIA`, `ALMUERZO`, `MERIENDA`, `CENA`, `DESAYUNO`, `TRAGOS`, `POSTRES`, `ENSALADAS`, `GUARNICION` |

Los enums se guardan como texto. En una base que ya existía, agregar un valor puede requerir SQL a mano (ver "Actualizar una base de v1.0.0" en el `README.md` de la raíz).

---

## 9. Diferencias con DER.pdf

`DER.pdf` (en la raíz del repositorio, de junio de 2026) es el diseño inicial y no refleja el modelo actual. No se modificó. Diferencias principales:

**Tablas que el PDF no tiene**

- Seguridad: `credenciales`, `roles`, `permisos`, `credencial_roles`, `roles_permisos`, `password_reset_tokens`, `token_revocado`.
- Auditoría: `reserva_evento`, `cliente_evento`, `empleado_evento`.
- Solicitudes de clientes: `solicitudes_cliente`, `solicitud_fotos_dni`.
- Devoluciones: `pagos_a_devolver`.
- Configuración: `configuracion_temporada`, `configuracion_pago`.
- Imágenes: `galeria_imagenes`, `mapa_balneario`.
- Tablas intermedias: `reserva_recurso`, `pedido_empleados`.

**Tablas del PDF que cambiaron o ya no existen**

| En el PDF | Hoy |
| :--- | :--- |
| `Metodo pago` (tabla) | No existe: es el enum `metodo_pago` en `pagos`. |
| `Usuarios` con nombre y contraseña | `usuarios` solo tiene `id` y `public_id`; el nombre de usuario y la contraseña cifrada están en `credenciales`. |
| `Clientes` con contraseña | La contraseña no está en `clientes`. Hoy tiene `dni` y `estado` booleano. |
| `Pedidos reserva` | Es `pedido_lugar` (herencia `JOINED`), con `recurso_id`, `paga_al_entregar` y `fecha_cierre_cuenta`. |
| `Pagos pedido reserva` | Es `pago_pedido_lugar`, con los datos de Mercado Pago. |
| `Pedido mesa`, `Pago pedido mesa`, `Entregas` como parte activa | Existen pero **no se usan** (sección 7). |
| `Rol(empleado)` | Es `rol`, con el enum `tipo_rol`. Aparte están los roles de seguridad (`roles`). |

**Relaciones que cambiaron**

- **Reserva y recurso:** en el PDF una reserva tiene un solo recurso (`id_recurso`); hoy es de muchos a muchos con `reserva_recurso`.
- **Pedido y empleado:** en el PDF un pedido tiene un empleado (`id_empleado`); hoy es de muchos a muchos con `pedido_empleados`. Además, el pedido tiene `cliente_id` opcional.
- **Ticket:** hoy cada ticket pertenece a un pago (`pagos_id`, uno a uno) y, opcionalmente, al empleado que cobró. En el PDF el empleado es obligatorio y el ticket no tiene clave primaria marcada.
- **Pagos de reserva:** en el PDF `Pagos reserva` tiene su propia clave y una FK a `Pagos`; hoy `pago_reserva` hereda de `pagos` y comparte su `id`.

**Columnas que cambiaron**

- `pedidos`: tiene `estado_pedido` (pago) y `estado_cocina` separados, `tipo_pedido`, `fecha_pedido` y `fecha_creacion`.
- `detalle_pedido`: tiene su propio `estado_cocina` y `fecha_creacion`.
- `productos`: `producto_disponible` en lugar de `estado`, y foto (`foto_url`, `foto_id_cloudinary`).
- `reservas`: suma `modalidad`, `requiere_revision`, `reservado`, `disponible_desde`, `disponible_hasta` y `fecha_creacion`.
- `pagos`: suma `payment_id_mp`; `descuento` es el porcentaje aplicado.
- `empleados`: suma `dni`, `email` y la dirección embebida (`calle`, `numero`, `ciudad`, `provincia`).
- `precio_recursos`: suma `modalidad`; las fechas son `fecha_vigencia` y `fecha_caducada` (tipo fecha, no fecha y hora).
- `sombrillas`: el tamaño es un enum; la columna del número se llama `numero_carpa` en las dos tablas, `carpas` y `sombrillas`.
- `canchas` y `piletas`: coinciden en lo esencial con el PDF.
