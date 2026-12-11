# Manual del carpero

[← Volver al índice](README.md)

## Para qué sirve el rol

El carpero consulta las reservas para recibir a los clientes en la playa y saber si pueden ingresar. En el menú lateral tiene una sola opción: **Gestión de reservas**.

**Lo que no puede hacer:** crear, confirmar, cobrar, cancelar ni modificar reservas, ni ver clientes, pagos o pedidos. El Panel lo aclara: "Podés consultar las reservas de los clientes. No podés modificarlas."

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Consultar quién puede ingresar

1. Entrá a **Gestión de reservas** (o tocá **Ver reservas** en el Panel).
2. Sin buscar nada, se ven las **reservas en curso hoy**.
3. Para encontrar otra reserva vigente, escribí en **Buscar** el código, el DNI o el nombre del cliente.

[Captura: Gestión de reservas en modo consulta]

Cada reserva muestra el cliente, el período, la modalidad, el código y un aviso de ingreso:

| Aviso | Qué hacer |
| :--- | :--- |
| **Puede ingresar** | La reserva está en regla. |
| **Falta cobrar antes de ingresar** / **Paga al llegar: cobrar antes de ingresar** | Mandá al cliente a administración para que pague antes de ocupar el lugar. |
| **Paga en el balneario · vence…** | Todavía no pagó. Si no paga en el día de inicio, la reserva vence. |
| **Esperando el pago online** | El cliente está pagando con Mercado Pago. |

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "No hay reservas para mostrar. Probá buscando por código, DNI o nombre del cliente." | Hoy no hay reservas en curso. Buscá la que necesites. |
| "No hay reservas que coincidan con la búsqueda." | Revisá el código, el DNI o el nombre. |
| "403 - Acceso Denegado" | Intentaste entrar a una pantalla que tu rol no tiene. Usá el menú lateral. |
