# Manual del administrador

[← Volver al índice](README.md)

## Para qué sirve el rol

El administrador tiene el control completo del sistema. Hace **todo lo que hace el gerente** (ver el [manual del gerente](gerente.md)) y, además:

- Configura la **temporada** y el **descuento por efectivo**.
- Crea y edita los **recursos** (carpas, sombrillas y cocheras) y sus **precios**.
- Crea empleados de **cualquier rol**, también otros administradores.

En el menú lateral ve, además de lo del gerente, **Configuración**. Dentro de **Inventario** tiene **Actualizar precios** y **Carga masiva**.

**Lo que no puede hacer:** modificar a otro administrador, ni darle a quien cobra la posibilidad de cambiar el descuento: ningún cobro acepta un porcentaje ni un monto a mano.

En el primer arranque del sistema existe una cuenta de administrador creada automáticamente. Su contraseña la define quien instala el sistema; no hay contraseñas por defecto.

Para ingresar, mirá [Ingresar al sistema](README.md#ingresar-al-sistema).

---

## Configuración

Solo el administrador entra a **Configuración**. Cada cambio queda registrado con su usuario.

[Captura: Configuración]

### Temporada

Solo se puede reservar dentro de la temporada vigente. Sin temporada cargada no se puede reservar.

1. Elegí **Inicio** y **Fin**.
2. Tocá **Guardar temporada**. **Descartar cambios** vuelve a los valores guardados.

- Si alguna reserva pendiente o confirmada queda fuera de las nuevas fechas, **no se puede guardar**: resolvé esas reservas primero.
- Las reservas existentes no cambian: las de modalidad temporada terminan en la fecha que tenían al crearse.
- **Las tarifas no se ajustan solas:** después de cambiar la temporada, revisá su vigencia en **Precios**.

### Descuento por efectivo

1. Escribí el **Porcentaje de descuento**. La pantalla muestra un ejemplo de cómo queda un total.
2. Tocá **Guardar descuento**.

- Se aplica **solo a los pagos en EFECTIVO**, en reservas y en pedidos. Con tarjeta o Mercado Pago (posnet) no hay descuento, y los pagos online tampoco lo tienen.
- Quien cobra ve el total ya con el descuento y no lo puede cambiar.

---

## Recursos y precios

### Editar un recurso

1. En **Inventario**, buscá el recurso (con **Buscar**, **Sector** y **Estado**) y tocá **Editar**.
2. Podés cambiar **Nombre**, **Sector**, **Número**, **Pasillo**, **Capacidad** y **Tamaño**.
3. **Reservable:** si lo destildás, no se pueden hacer reservas nuevas de ese recurso; las ya hechas no se cancelan.
4. Tocá **Guardar cambios**.

En **Precios** de cada recurso, **Agregar precio** o **Editar** un precio existente: **Modalidad**, **Precio ($)**, **Vigente desde** y **Vigente hasta**. Tocá **Guardar precio**.

[Captura: Inventario de recursos]

### Carga masiva de recursos

Crea varios recursos iguales de una vez, numerados.

1. En **Inventario**, tocá **Carga masiva**.
2. **Recurso:** **Tipo**, **Sector**, **Pasillo**, **Capacidad** y **Tamaño**.
3. **Numeración:** **Nombre base**, **Desde el número** y **Hasta el número**. La pantalla muestra cuántos se van a crear.
4. **Fechas y precios:** **Vigente desde**, **Vigente hasta** y el precio de cada modalidad. Hay que cargar al menos un precio mayor a 0. Una modalidad vacía se calcula desde la siguiente más larga (día = quincena ÷ 15, quincena = mes ÷ 2, mes = temporada ÷ meses del rango); si no hay una más larga, esa modalidad no se ofrece.
5. Tocá **Crear N recursos**.

### Actualizar precios de varios recursos

1. En **Inventario**, tocá **Actualizar precios**.
2. **¿Qué precios cambiar?:** **Tipo de recurso**, **Sector** y **Modalidad**.
3. **¿Cómo?:** **Subir o bajar un porcentaje** (un número negativo baja) o **Fijar un monto**.
4. Tocá **Ver vista previa** y revisá los ejemplos.
5. Tocá **Aplicar cambios** y confirmá con **Sí, aplicar**. No se puede deshacer.

Se modifican los precios que todavía no vencieron (vigentes y futuros). Las reservas ya hechas conservan su monto.

[Captura: Actualizar precios]

---

## Empleados

Igual que el gerente (ver [Empleados en el manual del gerente](gerente.md#empleados)), con estas diferencias:

- Puede crear empleados de **cualquier rol**, incluidos gerentes y administradores.
- Modifica a todos, **salvo a otro administrador**.

---

## Mensajes frecuentes

| Mensaje | Qué hacer |
| :--- | :--- |
| "Si alguna reserva pendiente o confirmada queda fuera de las nuevas fechas, no se puede guardar…" | Resolvé (cancelá o reubicá) esas reservas y volvé a guardar la temporada. |
| "No hay precios vigentes o futuros que coincidan con esa selección." | Cambiá los filtros de **Actualizar precios**. |
| "Cargá al menos un precio mayor a 0." | En la carga masiva, completá al menos un precio. |
| "Hay N libres que no se muestran porque no tienen tarifa cargada para esta modalidad." | Cargá el precio de esa modalidad en los recursos. |
| "Con esta modalidad la reserva terminaría… después del fin de la temporada" | Es un aviso del catálogo: la modalidad no entra en la temporada. Revisá las fechas de la temporada. |
