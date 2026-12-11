# Manual del repartidor

[← Volver al índice](README.md)

## Para qué sirve el rol

El repartidor lleva los pedidos a las **carpas y sombrillas** y, cuando el pedido se paga al entregar, lo cobra. En el menú lateral tiene una sola opción: **Reparto**.

**Lo que no puede hacer:** cargar pedidos, cancelarlos (eso lo hace la caja), atender mesas del salón (eso es del mozo) ni cambiar el descuento por efectivo.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Pantalla Reparto

Muestra los pedidos de carpas y sombrillas que la cocina ya marcó como listos. Se actualiza sola. Con **Buscar carpa o sombrilla** filtrás por lugar. Tiene tres filtros:

- **Por cobrar:** pedidos que el cliente paga al recibirlos. Primero se cobran.
- **Para entregar:** pedidos ya pagados, listos para llevar.
- **Entregados hoy:** lo que ya entregaste en el día.

[Captura: Pantalla Reparto]

### Entregar un pedido pagado

1. En **Para entregar**, buscá el pedido.
2. Llevalo al lugar y tocá **Marcar entregado**.
3. Confirmá que lo dejaste en destino.

### Cobrar y entregar un pedido que se paga al entregar

1. En **Por cobrar**, buscá el pedido.
2. Cobralo:
   - **Cobrar efectivo:** se muestra el total con el **descuento por efectivo** ya aplicado. Revisalo y tocá **Cobrar en efectivo**.
   - **Cobrar posnet:** se cobra con el posnet del balneario, sin descuento.
3. Se muestra el ticket. Tocá **Cerrar ticket**.
4. El pedido pasa a **Para entregar**: tocá **Marcar entregado** al dejarlo.

Un pedido que se paga al entregar **no se puede marcar entregado sin cobrarlo antes**.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "Si el pedido paga al entregar, primero hay que cobrarlo." | Cobralo con **Cobrar efectivo** o **Cobrar posnet** y después marcalo entregado. |
| "No tenés permiso para hacer esto con este pedido." | Es un pedido de mesa (lo atiende el mozo) o una acción que no te corresponde, como cancelar. Avisá en la caja. |
| "El pedido pudo haberse cobrado o cancelado." | Otra persona lo cobró o la caja lo canceló. Esperá a que se actualice la lista. |
| "El pedido ya está cobrado o tiene un pago en curso…" | Ya está cobrado. No cobres de nuevo. |
| "No se pudieron cargar los pedidos. Se volverá a intentar automáticamente." | Esperá: la pantalla reintenta sola. |

Si un cliente quiere cancelar un pedido, mandalo a la caja: el repartidor no cancela pedidos.
