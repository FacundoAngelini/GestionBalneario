# Manual del mozo

[← Volver al índice](README.md)

## Para qué sirve el rol

El mozo atiende **solo las mesas del salón**: abre la cuenta, carga lo que piden, lleva lo que sale de la cocina, cierra la cuenta y la cobra. En el menú lateral tiene una sola opción: **Mesas**.

**Lo que no puede hacer:** atender pedidos de carpas o sombrillas (eso es del repartidor), cancelar pedidos, cambiar el descuento por efectivo ni ver reservas.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Pantalla Mesas

Arriba está **Estado de mesas**, con cada mesa y su estado:

- **Libre:** no tiene cuenta.
- **Cuenta abierta:** se le pueden cargar productos.
- **Por cobrar:** la cuenta está cerrada y falta cobrarla.

Abajo está **Pedidos de mesa**, con dos filtros: **Listos para llevar** y **Entregados hoy**. La pantalla se actualiza sola.

[Captura: Estado de mesas]

### Abrir o continuar una cuenta

1. Tocá la mesa en **Estado de mesas**. Si estaba libre, se abre una cuenta nueva.
2. Se muestra **Mesa N** con el **Resumen de cuenta**.
3. Para volver a la grilla, tocá **Volver a mesas**.

### Cargar productos

1. En **Agregar productos**, elegí los productos y la cantidad.
2. Tocá **Agregar N producto(s)**. Los productos van a la cocina.

Para sacar un producto cargado por error, quitalo desde el **Resumen de cuenta** y confirmá. Solo se puede mientras la cuenta está abierta y sin cobrar.

[Captura: Cuenta de mesa]

### Llevar lo que está listo

1. En **Pedidos de mesa → Listos para llevar** aparecen los productos que la cocina marcó como listos.
2. Llevalos a la mesa y tocá **Marcar entregado**.

### Cerrar y cobrar la cuenta

1. Tocá **Cerrar cuenta** y confirmá. La cuenta deja de aceptar productos y la mesa queda **Por cobrar**.
2. Elegí cómo cobra el cliente:
   - **Cobrar en efectivo:** se muestra el total con el **descuento por efectivo** ya aplicado. Revisalo y tocá **Cobrar en efectivo**.
   - **Cobrar con Mercado Pago (posnet):** se cobra con el posnet del balneario, sin descuento.
3. Se muestra el ticket. Tocá **Cerrar ticket** al terminar.

El descuento lo define el administrador; quien cobra no lo puede cambiar.

### Otros casos

- **Reabrir:** con la cuenta cerrada y sin cobrar, la vuelve a abrir para sumar productos.
- **Liberar mesa:** si abriste una cuenta y no se cargó nada, la descarta y deja la mesa libre. No aparece si la cuenta tiene productos.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "No tenés permiso para hacer esto con este pedido." | Es un pedido de carpa o sombrilla: lo atiende el repartidor. |
| "La cuenta puede estar cerrada o ya cobrada." | Actualizá: otra persona la cerró o la cobró. Para sumar productos, usá **Reabrir**. |
| "La cuenta tiene que tener al menos un producto." | No se puede cerrar una cuenta vacía: usá **Liberar mesa**. |
| "La mesa puede tener ya una cuenta abierta." | Otra persona abrió la cuenta. Volvé a mesas y tocá la mesa de nuevo. |
| "No se pudo liberar la mesa" / "La cuenta pudo haber recibido productos." | La cuenta ya tiene productos: cerrala y cobrala. |
| "El pedido ya está cobrado o tiene un pago en curso…" | Ya se cobró. No cobres de nuevo. |
| "No se pudieron cargar las mesas. Se volverá a intentar automáticamente." | Esperá: la pantalla reintenta sola. |
