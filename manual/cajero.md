# Manual del cajero

[← Volver al índice](README.md)

## Para qué sirve el rol

El cajero supervisa todos los pedidos de comida: los cobra, los cancela, carga pedidos para llevar a una carpa o sombrilla y hace el cierre del día. En el menú lateral ve **Mesas**, **Reparto**, **Caja de pedidos** y **Pagos**.

**Lo que no puede hacer:** operar reservas, clientes o empleados; ver los pagos de reservas; registrar devoluciones (las registra un gerente o el administrador); cambiar el descuento por efectivo.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Caja de pedidos

Muestra los **pedidos de todos los lugares** y se actualiza sola. Arriba hay tres pestañas: **Pedidos**, **Nuevo pedido para llevar** y **Cierre del día**. El botón **Supervisar mesas** lleva a la pantalla de Mesas.

[Captura: Caja de pedidos]

### Buscar pedidos

En la pestaña **Pedidos** podés filtrar con **Buscar lugar** (por ejemplo "Carpa 12", "pasillo 3" o "mesa 5"), **Estado**, **Lugar** y **Fecha**. **Ver todos** quita los filtros.

### Cobrar un pedido

En el pedido, tocá:

- **Cobrar efectivo:** se muestra el total con el **descuento por efectivo** ya aplicado. Revisalo y tocá **Cobrar en efectivo**.
- **Cobrar posnet:** se cobra con el posnet del balneario, sin descuento.

Se muestra el ticket; tocá **Cerrar ticket**. **Ver ticket** lo vuelve a mostrar para reimprimirlo.

Una mesa con la cuenta abierta muestra **Cuenta abierta: ir a mesas**: se cobra desde **Mesas**, con la cuenta cerrada.

### Cancelar un pedido

- **Sin cobrar:** tocá **Cancelar pedido** y confirmá. No se puede deshacer.
- **Ya cobrado:** tocá **Cancelar pedido**, escribí el **Motivo de la cancelación** (entre 5 y 300 caracteres) y tocá **Anular pago y cancelar**. El pago se anula y queda en **Pagos a devolver** para que un gerente o el administrador registre la devolución.

El repartidor no cancela pedidos: si un cliente quiere cancelar, lo hace la caja.

### Nuevo pedido para llevar

Es un pedido que se carga en la caja y se lleva a una carpa o sombrilla.

1. Tocá la pestaña **Nuevo pedido para llevar**.
2. **1. Lugar:** elegí **Carpa** o **Sombrilla** y buscala por número.
3. **2. Productos:** elegí los productos y la cantidad.
4. **3. Cómo se paga:**
   - **Paga ahora en efectivo:** se cobra en el momento, con el descuento por efectivo, y entra a cocina.
   - **Paga ahora con posnet:** se cobra en el momento con el posnet y entra a cocina.
   - **Paga el repartidor al entregar:** entra a cocina sin cobrar; lo cobra el repartidor al entregarlo.
5. Tocá **Cargar pedido**.

[Captura: Nuevo pedido para llevar]

### Cierre del día

1. Tocá la pestaña **Cierre del día** y elegí el **Día**.
2. Ves el **Total cobrado** y su detalle en **Efectivo**, **Mercado Pago (posnet)** y **Mercado Pago online**.
3. En **Qué tiene que entregar cada uno** aparece cada persona que cobró: cuánto tiene que entregar en efectivo y cuánto cobró con posnet. Lo anulado figura aparte y no suma.

Incluye **solo los cobros de pedidos**: las reservas no entran en este cierre. Si no carga, tocá **Actualizar**.

[Captura: Cierre del día]

---

## Mesas y Reparto

El cajero puede entrar a **Mesas** y a **Reparto** para ayudar o atender una consulta, con las mismas pantallas que el mozo y el repartidor. Mirá el [manual del mozo](mozo.md) y el [manual del repartidor](repartidor.md).

## Pagos

En **Pagos** el cajero ve **solo los pagos de pedidos**. Se filtra por **Desde**, **Hasta**, **Método de pago** y **Estado**; **Limpiar filtros** los quita y **Ver detalle** abre un pago.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "El pedido ya está cobrado o tiene un pago en curso en Mercado Pago." | No lo cobres: ya está pagado o el cliente lo está pagando online. |
| "El pedido pudo haberse pagado o cancelado." | Esperá a que se actualice la lista y revisá su estado. |
| "No se pudo cancelar el pedido pagado" | Revisá que el motivo tenga entre 5 y 300 caracteres y probá de nuevo. |
| "Revisá los productos y el lugar, y volvé a intentar." | Algún dato del pedido para llevar no es válido. |
| "El lugar o alguno de los productos ya no existe." | El producto se agotó o el lugar se dio de baja. Elegí otro. |
| "El pedido todavía no tiene ticket." | El ticket existe recién después de cobrar. |
| "No se pudo cargar el cierre. Tocá Actualizar para intentar de nuevo." | Tocá **Actualizar**. |
