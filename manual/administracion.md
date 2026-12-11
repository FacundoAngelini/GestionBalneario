# Manual de administración

[← Volver al índice](README.md)

## Para qué sirve el rol

Administración atiende el mostrador: gestiona las reservas, las carga y las cobra, administra los clientes y resuelve sus solicitudes. En el menú lateral ve **Gestión de reservas**, **Inventario**, **Clientes**, **Solicitudes** y **Pagos**. Arriba, el botón **Pendientes (N)** lleva directo a las reservas que esperan atención.

**Lo que no puede hacer:**

- Operar pedidos de comida, productos, galería ni el mapa.
- Gestionar empleados.
- Modificar recursos o precios: el **Inventario** es de solo lectura.
- Ver los pagos de pedidos: en **Pagos** ve solo los de reservas.
- Registrar devoluciones (lo hace un gerente o el administrador).
- Cambiar la temporada o el descuento por efectivo.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Gestión de reservas

Arriba están **Actualizar** y **Nueva reserva presencial**. Las reservas se ordenan en pestañas:

| Pestaña | Qué muestra |
| :--- | :--- |
| **Revisar** | Reservas con un aviso que alguien tiene que mirar (por ejemplo, un pago que llegó tarde). Aparece solo si hay alguno. |
| **Pendientes** | Reservas sin confirmar: las que se pagan al llegar y las que esperan el pago online. |
| **Por cobrar** | Reservas confirmadas o terminadas que todavía no se cobraron. |
| **Ingreso** | Las reservas en curso hoy, con el aviso "Puede ingresar" o "Falta cobrar antes de ingresar". |
| **Todas** | Todas, con **Buscar** (código, DNI o nombre) y filtro de **Estado**. |

[Captura: Gestión de reservas]

### Atender una reserva pendiente

- **Cobrar y confirmar:** el cliente paga ahora. Elegí el **Medio de pago** y confirmá con **Sí, registrar cobro**. La reserva queda confirmada y cobrada.
- **Confirmar:** la reserva queda confirmada y sin cobrar; después aparece en **Por cobrar**.
- **Rechazar:** no se acepta la reserva y los recursos se liberan. Confirmá con **Sí, rechazar**.

### Registrar un cobro

1. En la reserva, tocá **Registrar cobro**.
2. Elegí el **Medio de pago**: **Efectivo**, **Tarjeta (posnet)** o **Mercado Pago (posnet)**. La transferencia no se acepta.
3. Con efectivo se muestra el **Descuento por efectivo** y el total ya descontado. El sistema calcula el monto final: no se puede cambiar.
4. Tocá **Sí, registrar cobro**. Queda registrado quién cobró.
5. Con **Ver comprobante** se ve el comprobante de cobro para imprimir. Es interno y no fiscal.

### Anular un cobro

1. Tocá **Anular cobro**.
2. Escribí el **Motivo (obligatorio)**, por ejemplo un reembolso o un cobro hecho por error.
3. Si hay que devolverle el dinero al cliente, marcá **Hay que devolverle el dinero al cliente**: queda pendiente en **Pagos a devolver** y el cliente lo ve en sus reservas.
4. Tocá **Sí, anular cobro**. La reserva sigue confirmada, pero queda sin cobrar.

### Cancelar una reserva

- Tocá **Cancelar reserva** y confirmá con **Sí, cancelar**. Los recursos se liberan y no se puede deshacer.
- Una reserva **cobrada** no se cancela directamente: primero hay que **anular el cobro**.

### Resolver un aviso de la pestaña Revisar

1. Hacé primero lo que haga falta (anular el cobro, cancelar la reserva o devolver desde Mercado Pago).
2. Tocá **Marcar como resuelto**, escribí **Qué se hizo (obligatorio)** y confirmá con **Sí, marcar como resuelto**.

Marcar como resuelto **no cancela ni devuelve nada**: solo deja registrado lo que hiciste.

---

## Reserva presencial (en el mostrador)

1. En **Gestión de reservas**, tocá **Nueva reserva presencial**.
2. **Paso 1:** escribí el **DNI del cliente** y tocá **Buscar cliente**. Si no existe, tocá **Crear cliente y reservar**. Con el cliente identificado, tocá **Elegir recursos**.
3. **Paso 2:** elegí **Modalidad**, **Entrada** y **Salida**, tocá **Ver disponibilidad**, elegí los recursos y tocá **Reservar**.
4. **Paso 3:** revisá los datos. Si el cliente paga ahora, elegí el **Medio de pago** y tocá **Confirmar y cobrar**. Si no, tocá **Confirmar sin cobrar**: después la cobrás desde **Por cobrar**.
5. Al terminar podés **Ver e imprimir comprobante**, **Volver a Gestión** o empezar **Otra reserva presencial**.

Una cuenta de cliente desactivada no puede tener reservas: reactivala primero. Para cortar la carga a medias, tocá **Cancelar reserva presencial**.

[Captura: Confirmar reserva presencial]

---

## Clientes

**Clientes** tiene la lista con **Buscar** y un filtro de **Estado** (**Activos**, **Dados de baja**, **Todos**). **Ver ficha** abre los datos, las reservas activas y anteriores, y el historial de la ficha.

### Dar de alta un cliente

1. Tocá **Nuevo cliente**.
2. Completá los datos personales y la **Cuenta de acceso**: nombre de usuario y **Contraseña provisoria**.
3. Entregale la contraseña al cliente y recomendale cambiarla en su perfil. No se vuelve a mostrar.

### Modificar, dar de baja o reactivar

- **Editar datos:** el DNI se corrige solo si se cargó mal. Al guardar se revisan todos los datos.
- **Dar de baja:** el cliente no puede iniciar sesión ni reservar. Sus datos y su historial se conservan.
- **Reactivar cuenta:** el cliente puede volver a ingresar y reservar.

La baja y la reactivación piden un **Motivo (obligatorio)**, que queda en el historial junto con tu usuario.

---

## Solicitudes

Son los pedidos que hacen los clientes. Se filtran por **Pendientes**, **Aprobadas**, **Rechazadas** y **Todas**, y por tipo:

| Tipo | De dónde viene | Qué pasa al aprobarla |
| :--- | :--- | :--- |
| **Reactivación de cuenta** | El cliente la pide al ingresar con una cuenta dada de baja. | La cuenta vuelve a estar activa. |
| **Cambio de DNI** | El cliente la pide desde su perfil, con fotos del frente y del dorso. | Se cambia el DNI de la cuenta. |
| **Cancelación de reserva** | El cliente la pide desde "Mis reservas" para una reserva pagada, con 48 horas o más de anticipación. | La reserva se cancela (también su cochera, si tiene) y el 100 % del pago queda en **Pagos a devolver**. |

Para resolver una solicitud:

1. Revisá el detalle. En un cambio de DNI, tocá **Ver fotos** para ver el documento; **Ocultar fotos** las cierra.
2. Tocá **Aprobar**, o **Rechazar** con un **Motivo (obligatorio)**.

El cliente recibe un mail en los dos casos; si se rechaza, el mail incluye el motivo. Las fotos del DNI se borran al resolver la solicitud. Hasta que se resuelve, una reserva con pedido de cancelación sigue vigente.

[Captura: Solicitudes de clientes]

---

## Inventario y Pagos

- **Inventario:** consulta de carpas, sombrillas y cocheras con sus precios, con filtros de **Sector** y **Estado**. Es de solo lectura: los cambios los hace el administrador.
- **Pagos:** solo los pagos de reservas, con filtros de fechas, **Método de pago** y **Estado**. **Ver detalle** muestra el cobro y, si corresponde, su devolución.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "Para cancelar esta reserva, primero anulá el cobro." | Anulá el cobro con un motivo y después cancelala. |
| "La cuenta de este cliente está desactivada. No se pueden hacer reservas a su nombre." | Reactivá la cuenta desde su ficha. |
| "Alguno de los recursos ya no está libre…" | Otra persona lo reservó. Buscá de nuevo la disponibilidad. |
| "El DNI pedido no es válido. Rechazá la solicitud indicando el motivo" | Rechazá el cambio de DNI explicando el motivo. |
| "Ese DNI ya lo usa otra cuenta de cliente. Rechazá la solicitud indicando el motivo" | Rechazá el cambio de DNI. |
| "El cliente está dado de baja. Rechazá la solicitud" | Rechazala: no se puede cambiar el DNI de una cuenta de baja. |
| "No se pudo completar la acción" | Actualizá la lista: otra persona pudo haber cambiado la reserva. |
