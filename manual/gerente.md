# Manual del gerente

[← Volver al índice](README.md)

## Para qué sirve el rol

El gerente supervisa todo el balneario. Hace **todo lo que hace administración** y, además, opera los pedidos, el menú, la galería y el mapa, ve todos los pagos, registra devoluciones y gestiona a los empleados de menor rango.

En el menú lateral ve **Gestión de reservas**, **Mesas**, **Cocina**, **Reparto**, **Caja de pedidos**, **Inventario**, **Clientes**, **Solicitudes**, **Empleados**, **Productos**, **Galería**, **Pagos** y **Pagos a devolver**.

**Lo que no puede hacer:**

- Cambiar la temporada ni el descuento por efectivo (solo el administrador).
- Crear o modificar recursos y precios: el **Inventario** es de solo lectura.
- Modificar a otro gerente o a un administrador.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Lo que comparte con otros roles

| Tarea | Dónde está explicada |
| :--- | :--- |
| Reservas, reserva presencial, cobros, clientes, solicitudes e inventario | [Manual de administración](administracion.md) |
| Caja de pedidos, pedido para llevar y cierre del día | [Manual del cajero](cajero.md) |
| Mesas | [Manual del mozo](mozo.md) |
| Cocina | [Manual del cocinero](cocinero.md) |
| Reparto | [Manual del repartidor](repartidor.md) |

En **Pagos** el gerente ve **todos** los pagos, de reservas y de pedidos.

---

## Productos

**Productos** abre el **Menú**, con todos los productos (también los agotados).

### Cargar un producto

1. Tocá **Cargar producto**.
2. Completá **Nombre del producto**, **Precio** y **Categoría**, y guardá.

El nombre no se puede repetir.

### Modificar un producto

1. En el menú, tocá **Ver más** en el producto.
2. **Editar producto:** cambia el nombre, el precio y la categoría.
3. **Foto del producto:** **Subir foto** o **Reemplazar foto** (JPG, PNG o WEBP, hasta 5 MB), o **Quitar foto**.
4. **Dar de baja** marca el producto como **Agotado**: los clientes no lo pueden pedir. **Reactivar** lo vuelve a poner a la venta.

Los productos no llevan stock: están disponibles o agotados.

[Captura: Detalle del producto]

---

## Galería y mapa

**Galería** tiene dos partes.

**Galería del balneario** (fotos del inicio, hasta 20):

1. Elegí la imagen (JPG, PNG o WEBP, hasta 5 MB) y, si querés, una **Descripción (opcional)**, que se usa como texto alternativo.
2. Tocá **Subir imagen**.
3. **Marcar como portada** elige la foto principal del inicio. **Quitar** la saca de la galería.

**Mapa del balneario** (una sola imagen): se muestra al elegir recursos para reservar. Conviene que marque los pasillos de las carpas. Subir otro mapa reemplaza al anterior.

[Captura: Galería del balneario]

---

## Pagos a devolver

Acá quedan los pagos que hay que devolver: cobros anulados, pedidos pagados que se cancelaron, reservas pagadas cuya cancelación se aprobó, y pagos de Mercado Pago que no se pudieron aplicar (un segundo pago, uno tardío o uno con monto distinto).

Se filtra por **Pendientes**, **Devueltos** y **Todos**, y por **Reservas** o **Pedidos**. Cada pago indica **Dónde se devuelve**.

### Registrar una devolución

La devolución **se hace a mano**: desde el panel de Mercado Pago si el pago fue online, o por el mismo medio (caja o posnet) si se cobró en el mostrador. Después se registra acá:

1. Tocá **Registrar devolución**.
2. Completá la **Fecha de la devolución**, el **Monto devuelto** y el **Motivo (obligatorio)**.
3. Tocá **Confirmar devolución**. Queda registrado con tu usuario y el cliente lo ve en su cuenta.

Si devolvés menos que el total, es una **devolución parcial**: el pago queda cerrado con ese monto y no se puede registrar el resto después. Explicá en el motivo por qué se devuelve menos.

[Captura: Pagos a devolver]

---

## Empleados

**Empleados** muestra la lista con filtros de **Rol**, **Sector** y **Estado**. El gerente ve a los gerentes y a los roles de menor rango, y **modifica solo a los de menor rango**. En la ficha de un par o de un superior aparece "Solo lectura".

### Dar de alta un empleado

1. Tocá **Nuevo empleado**.
2. Completá los datos personales (con **CUIT** de 11 números, sin guiones), el **Domicilio** y los **Datos laborales**: **Rol**, **Sector** y **Sueldo**. El rol no se puede cambiar después.
3. Completá la **Cuenta de acceso**: nombre de usuario y **Contraseña inicial**. Entregásela al empleado y recomendale cambiarla en su perfil. No se vuelve a mostrar.

El gerente puede crear: administración, carpero, cajero, mozo, cocinero y repartidor.

### Cambiar el estado de un empleado

1. En la ficha, tocá **Cambiar estado**.
2. Elegí el **Nuevo estado**: **Activo**, **De vacaciones**, **De licencia**, **Suspendido** o **Dado de baja**.
3. Escribí el motivo cuando lo pida y tocá **Confirmar cambio**.

- Con **De vacaciones**, **De licencia** o **Suspendido**, el empleado puede ingresar, pero solo para ver su perfil y su historial.
- Con **Dado de baja**, no puede iniciar sesión. Un empleado dado de baja solo puede volver a **Activo**.
- El cambio corta sus sesiones abiertas.

La contraseña del empleado la cambia él mismo desde su perfil.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "No tenés permiso para crear un empleado con ese rol" | Ese rol lo crea el administrador. |
| "Solo lectura: no podés modificar a este empleado…" | Es de tu mismo rango o de uno superior: pedíselo al administrador. |
| "Un empleado dado de baja solo puede reactivarse (pasa a Activo)" | Elegí **Activo** como nuevo estado. |
| "La imagen supera los 5 MB" | Elegí una imagen más liviana. |
| "La galería tiene 20 imágenes, el máximo…" | Quitá una para agregar otra. |
