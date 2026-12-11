# Frontend de pedidos: base compartida (F.0)

Las pantallas de mozo, cocinero, repartidor, cajero y cliente están terminadas. Este archivo describe lo que comparten, para cambiarlas sin pisarse. Antes de empezar, leé `docs/flujos.md` (secciones 2, 3 y 4) y `docs/roles-y-permisos.md`.

## Quién toca qué

| Carpeta | Qué hay | Quién la toca |
| --- | --- | --- |
| `feature/mesas/` | Pantalla del mozo (`/pedidos/mesas`) | Quien hace mozo |
| `feature/cocina/` | Pantalla del cocinero (`/pedidos/cocina`) | Quien hace cocina |
| `feature/reparto/` | Pantalla del repartidor (`/pedidos/reparto`) | Quien hace reparto |
| `feature/caja/` | Pantalla del cajero (`/pedidos/caja`) | Quien hace caja |
| `feature/mis-pedidos/` | Pantalla del cliente (`/pedidos/mis-pedidos`) | Quien hace cliente |
| `data-access/`, `ui/`, `pedidos.routes.ts` | Lo compartido | Nadie sin acordarlo: cambiar un contrato rompe a los demás |

- No hace falta tocar `app.routes.ts`, `pedidos.routes.ts` ni el menú: las rutas, el `roleGuard` y los ítems del menú ya están.
- Si una pantalla necesita un componente propio, va dentro de su carpeta (`feature/cocina/columna-cocina/…`). Si después lo quiere usar otra pantalla, se pasa a `ui/` de común acuerdo.
- Mobile first: mozo, repartidor y cocinero usan la pantalla de pie, con el celular. Las pantallas del personal se ven como panel de control; la del cliente, más cálida.

## Rutas y roles

| Ruta | Roles (`roles.constants.ts`) | Notas |
| --- | --- | --- |
| `/pedidos/mesas` | `ROLES_PEDIDOS_MESAS`: MOZO, CAJERO, GERENTE, ADMIN | El cajero tiene las mismas acciones que el mozo |
| `/pedidos/cocina` | `ROLES_PEDIDOS_COCINA`: COCINERO, GERENTE, ADMIN | |
| `/pedidos/reparto` | `ROLES_PEDIDOS_REPARTO`: REPARTIDOR, CAJERO, GERENTE, ADMIN | El cajero tiene las mismas acciones que el repartidor |
| `/pedidos/caja` | `ROLES_PEDIDOS_CAJA`: CAJERO, GERENTE, ADMIN | |
| `/pedidos/mis-pedidos` | `ROLES_PEDIDOS_CLIENTE`: CLIENTE | |

En **reparto** no se cancelan pedidos: lo hacen CAJERO, GERENTE y ADMIN desde Caja. El repartidor recibe 403 (`PATCH /pedidos/{id}/cancelar`). La constante `ROLES_CANCELAN_PEDIDO_REPARTO` quedó sin uso.

## Modelos (`data-access/pedido-model.ts`)

Son copias exactas de los DTO del backend. Si cambia un DTO, se cambia acá y en este README.

| Tipo | Backend |
| --- | --- |
| `EstadoPedido`: `PENDIENTE_PAGO \| CONFIRMADO \| PREPARANDO \| ENTREGADO \| CANCELADO` | `EEstadoPedido` (pago) |
| `EstadoCocina`: `PENDIENTE \| PREPARANDO \| LISTO \| ENTREGADO` | `EEstadoCocina` |
| `TipoPedido`: `CARPA \| SOMBRILLA \| MESA`; `TipoLugar`: `CARPA \| SOMBRILLA` | `ETipoPedido` |
| `MetodoCobroPedido`: `EFECTIVO \| MERCADO_PAGO` | `MetodoPago` admitido en pedidos |
| `Pedido`, `DetallePedido` | `PedidoResponse`, `DetallePedidoResponse` |
| `CobroPedido { monto, descuentoPorcentaje, metodoPago, online }` | `CobroPedidoDTO` (campo `cobro`, en un pedido pagado) |
| `DetallePedidoRequest { cantidad, productoId }` | `DetallePedidoRequest` |
| `PedidoMesaRequest`, `PedidoOnlineRequest`, `PedidoPresencialRequest` | `PedidoLugarDTO` (la mesa va en `recursoPublicId`) |
| `PedidoPresencialResponse { pedido, ticket \| null }` | `PedidoPresencialResponse` |
| `TicketPedido`, `LineaTicket` | `TicketPedidoDTO`, `TicketPedidoDTO.Linea` |
| `CobroMesaRequest`, `CancelarPagadoRequest` (motivo de `MIN_MOTIVO_CANCELACION` a `MAX_MOTIVO_CANCELACION`) | `CobroMesaRequest`, `CancelarPedidoPagadoDTO` |
| `Mesa` | `MesaDTO` |
| `EstadoMesa { mesaPublicId, numero, cuentaPublicId \| null, cuentaCerrada }` | `EstadoMesaDTO` |
| `CotizacionEfectivo { subtotal, descuentoPorcentaje, descuentoMonto, total }` | `CotizacionEfectivoDTO` |
| `CierreDia`, `CierreEmpleado` | `CierreDiaDTO`, `CierreDiaDTO.Empleado` |
| `PagoPedido` (ojo: el campo se llama `eestadoPago`) | `PagoDTO` |

Etiquetas y clases: `ETIQUETA_ESTADO_PEDIDO`, `CLASE_ESTADO_PEDIDO`, `ETIQUETA_ESTADO_COCINA`, `CLASE_ESTADO_COCINA`, `ETIQUETA_TIPO_PEDIDO`, `ETIQUETA_METODO_COBRO_PEDIDO` y `codigoPedido(publicId)` (8 caracteres). Las clases usan `.estado--*` de `styles.css`.

## Servicios (`data-access/`)

El JWT lo pone el interceptor. Todos devuelven `Observable`.

**`PedidoService`**
```ts
obtener(publicId): Observable<Pedido>
misPedidos(): Observable<Pedido[]>                                   // GET /pedidos/mios (solo CLIENTE, por token; F.6)
listar(filtros?: FiltrosPedidos): Observable<Pedido[]>              // GET /pedidos?tipoPedido&estadoPedido&fecha
crearMesa(req: PedidoMesaRequest): Observable<Pedido>               // POST /pedidos/mesa
crearOnline(req: PedidoOnlineRequest): Observable<Pedido>           // POST /pedidos/lugar/online (linkPago, 10 min)
crearPresencial(req: PedidoPresencialRequest): Observable<PedidoPresencialResponse>
agregarDetalle(pedidoId, req: DetallePedidoRequest): Observable<DetallePedido>
quitarDetalle(detalleId): Observable<void>
cocina(): Observable<Pedido[]>
entregadosDeHoy(): Observable<Pedido[]>                             // GET /pedidos/entregados (mozo: mesas; repartidor: carpas y sombrillas)
pedidosMesaListos(): Observable<Pedido[]>                            // GET /pedidos/mesas/pedidos-listos
reparto(): Observable<Pedido[]>
marcarPreparando(id) / marcarListo(id) / marcarEntregado(id): Observable<Pedido>
cancelar(id): Observable<void>                                      // sin pagar
cancelarPagado(id, motivo): Observable<void>                        // pagado: queda en pagos a devolver
```

**`CuentaMesaService`**
```ts
listarMesas(): Observable<Mesa[]>                                   // GET /recursos-mesas
listarEstados(): Observable<EstadoMesa[]>                           // GET /pedidos/mesas (estado calculado en servidor)
abrirCuenta(mesaPublicId): Observable<Pedido>                        // POST /pedidos/mesa/{mesaPublicId}/cuenta
cuentaAbierta(numero): Observable<Pedido>                           // 404 = la mesa no tiene cuenta abierta
cerrarCuenta(id) / reabrirCuenta(id): Observable<Pedido>
liberarMesa(id): Observable<void>                                    // PATCH /pedidos/{id}/liberar-mesa; 409 si la cuenta tiene productos
historial(numero, fecha?): Observable<Pedido[]>
```

**`CobroPedidoService`**
```ts
cobrarMesa(id, metodo: MetodoCobroPedido): Observable<TicketPedido> // exige la cuenta cerrada
cobrarEfectivo(id): Observable<TicketPedido>                         // 409 si ya está cobrado
cobrarPosnet(id): Observable<TicketPedido>                           // total sin descuento; mismas reglas que cobrarEfectivo
cierreDelDia(fecha): Observable<CierreDia>                           // GET /pagos/cierre?fecha= (CAJERO, GERENTE, ADMIN)
cotizarEfectivo(id): Observable<CotizacionEfectivo>                  // cotización autoritativa del servidor
ticket(id): Observable<TicketPedido>                                 // reimprimir
pagoDelPedido(id): Observable<PagoPedido>                            // GET /pagos/pedido/{id}
```

## Errores (`data-access/errores-pedido.ts`)

```ts
mensajeErrorPedido(e: HttpErrorResponse, accion: AccionPedido): string
ErroresPedido.mostrar(e, accion): Promise<void>   // abre shared/mensaje-dialog con TITULO_ERROR_PEDIDO[accion]
```
`AccionPedido`: `cargar`, `crear`, `agregarProducto`, `quitarProducto`, `cambiarEstadoCocina`, `entregar`, `cancelar`, `cancelarPagado`, `cuentaMesa`, `cerrarCuenta`, `reabrirCuenta`, `liberarMesa`, `cobrar`, `ticket`.

- **401:** no muestra nada, porque `errorInterceptor` ya avisa que la sesión venció.
- **403:** "No tenés permiso para hacer esto con este pedido." (alcance por lugar).
- **404:** el texto depende de la acción. Por ejemplo, `cuentaMesa` dice "La mesa no tiene una cuenta abierta".
- **400, 409 y 422:** el mensaje del backend sin el prefijo del handler. Los mensajes técnicos o de validación de campos se reemplazan por un texto de respaldo.
- **5xx y sin conexión:** un mensaje genérico.

## Actualización automática (`data-access/actualizacion-periodica.ts`)

```ts
actualizacionPeriodica<T>(fuente: () => Observable<T>, { intervaloMs, activa?: Signal<boolean> })
  → { datos, cargando, error, ultimaActualizacion, pausada, refrescar() }
```
- Se llama en el constructor del componente.
- Consulta al entrar y después cada `intervaloMs`.
- Con la pestaña oculta se pausa, y al volver consulta enseguida.
- No superpone consultas, un error no corta el ciclo y se limpia sola al destruir el componente.
- Los intervalos están en `pedidos.constants.ts`: `INTERVALO_COCINA_MS` (10 s), `INTERVALO_REPARTO_MS` (15 s), `INTERVALO_MESAS_MS` y `INTERVALO_CAJA_MS` (20 s), `INTERVALO_MIS_PEDIDOS_MS` (15 s, cliente).
- Después de una acción, llamá a `refrescar()` para ver el cambio sin esperar.

## Componentes (`ui/`)

| Componente | Uso |
| --- | --- |
| `EtiquetaEstadoPedido` | `<app-etiqueta-estado-pedido [pago]="p.estadoPedido" [cocina]="p.estadoCocina" [pagaAlEntregar]="p.pagaAlEntregar" />` |
| `TarjetaPedido` | `<app-tarjeta-pedido [pedido]="p" [procesando]="id() === p.publicId"><button acciones class="btn btn--primary">…</button></app-tarjeta-pedido>`. La usan caja, mesas y reparto. Sin `estado` ni `tono`, la cabecera muestra el estado de pago; `detalles` limita los productos; `mostrarCocina` y `mostrarImporte` son opcionales. Con botones dentro de `@if`, envolvelos en `<ng-container ngProjectAs="[acciones]">`. Todo botón lleva la clase `btn`. |
| `FiltrosEstado` | `<app-filtros-estado [opciones]="filtros()" [(valor)]="filtro" etiqueta="Filtrar pedidos" />`, con `opciones` de `{ valor, etiqueta, cantidad }`. |
| `SelectorProductos` | `<app-selector-productos [productos]="lista" [(seleccion)]="seleccion" [deshabilitado]="false" />`. La lista la elige la pantalla: `ProductoService.disponibles()` para el cliente, `ProductoService.listar()` para el personal. `aDetallesRequest(seleccion)` arma `pedidos` para el backend. |
| `ResumenCuenta` | `<app-resumen-cuenta [lineas]="lineasDePedido(p)" [total]="p.total" [editable]="!p.cuentaCerrada" [quitando]="clave" (quitar)="quitar($event)" />`. Con una selección: `lineasDeSeleccion(sel)` y sin `total`, que se suma solo (`totalDeLineas`). Al quitar emite el publicId del detalle. |
| `TicketPedidoVista` | `<app-ticket-pedido [ticket]="t" />`. El botón "Imprimir" usa `window.print()`. Va dentro de la página, nunca en un diálogo, porque la impresión los oculta. Lo que no deba imprimirse lleva `class="no-imprimir"`. |
| `CobroEfectivo` (servicio) y `ConfirmarCobroEfectivo` (diálogo) | `const ticket = await cobroEfectivo.cobrar(pedido)`. Primero pide la cotización al servidor, confirma y cobra sin enviar importes; devuelve `TicketPedido \| null`. Con `null`, recargá la lista. |
| `CobroPosnet` (servicio, en `data-access/`) | `const ticket = await cobroPosnet.cobrar(pedido)`. Igual que `CobroEfectivo`, para el posnet: confirma el total sin descuento y registra el cobro. |

Ejemplo, lista de cocina:
```ts
export class Cocina {
  private readonly pedidos = inject(PedidoService);
  private readonly errores = inject(ErroresPedido);
  protected readonly lista = actualizacionPeriodica(() => this.pedidos.cocina(), { intervaloMs: INTERVALO_COCINA_MS });
  protected readonly procesando = signal<string | null>(null);

  protected marcarListo(p: Pedido): void {
    this.procesando.set(p.publicId);
    this.pedidos.marcarListo(p.publicId).subscribe({
      next: () => { this.procesando.set(null); this.lista.refrescar(); },
      error: (e: HttpErrorResponse) => { this.procesando.set(null); void this.errores.mostrar(e, 'cambiarEstadoCocina'); this.lista.refrescar(); },
    });
  }
}
```

Ejemplo, cobro en efectivo con ticket:
```ts
protected readonly ticket = signal<TicketPedido | null>(null);
protected async cobrar(p: Pedido): Promise<void> {
  const ticket = await this.cobroEfectivo.cobrar(p);
  if (ticket) this.ticket.set(ticket);   // y en el template: <app-ticket-pedido [ticket]="t" />
  this.lista.refrescar();
}
```

## Pantalla del cliente (F.6, `feature/mis-pedidos/`)

- Dos pestañas en `/pedidos/mis-pedidos?vista=pedir|seguimiento`. Sin `vista`, abre "Mis pedidos" si hay uno sin pagar dentro del plazo.
- **Pedir** (`nuevo-pedido/`): menú con fotos (`menu-cliente/`, con `ProductoService.disponibles()`; sin foto o si no carga, un reemplazo color arena), carrito fijo abajo con `ResumenCuenta` y el lugar. Los lugares salen de sus reservas (`lugaresParaPedir`: carpas y sombrillas de reservas `CONFIRMADA` que incluyen hoy, la misma regla del backend). Con un solo lugar queda elegido. Al confirmar, `crearOnline` y redirección a `linkPago` (`irAMercadoPago`, de `reservas/feature/confirmar-solicitud`).
- **Mis pedidos**: `actualizacionPeriodica(misPedidos)`, "En curso" y "Anteriores", con `tarjeta-mi-pedido/` (la del personal, `TarjetaPedido`, no muestra el plazo ni las devoluciones y siempre muestra cocina). Cuenta regresiva cada segundo con `vencimientoPago`; al vencer se ocultan pagar y cancelar y se vuelve a consultar. Cancelar con confirmación (`PATCH /cancelar`); el estado de cocina se ve solo con el pedido pagado. Devoluciones de pedidos con `GET /pagos/a-devolver/mios`.
- Reglas sin Angular en `pedido-cliente.ts` (con su spec); datos de prueba en `pedido-de-prueba.ts`.
- El cliente no paga en efectivo un pedido online (decisión de F.6): solo Mercado Pago.

## Reglas para recordar

- **Pago y cocina son estados separados.** Un pedido online entra a cocina solo pagado. Sin pagar entran solo las mesas y los pedidos para llevar con `pagaAlEntregar`.
- **Alcance por lugar:** el mozo opera solo mesas y el repartidor solo carpas y sombrillas. Fuera de eso, 403.
- **Paga al entregar:** se cobra (`cobrarEfectivo` o `cobrarPosnet`) antes de marcarlo entregado; si no, 409.
- **Cuenta de mesa:** se agregan o quitan productos solo con la cuenta abierta y sin cobrar. Se cobra solo con la cuenta cerrada. Una cuenta abierta sin productos se descarta con `liberarMesa`. Un pedido de carpa o sombrilla no se edita: se cancela y se carga de nuevo.
- **Descuento por efectivo:** lo calcula el backend. La cotización (`GET /pedidos/{id}/cotizacion-efectivo`) y el cobro no reciben importes ni porcentajes del cliente; la pantalla muestra el total de la cotización y el ticket confirma el importe aplicado.
- **Pantalla de mesas:** el resumen `GET /pedidos/mesas` solo incluye mesas 1–50 y sus cuentas pendientes; `GET /pedidos/mesas/pedidos-listos` trae las mesas con algún producto LISTO; la tarjeta muestra solo esos productos (`detallesEn(pedido, 'LISTO')`). "Entregados hoy" muestra las mesas con algo ya llevado. Con la cuenta cerrada se cobra en efectivo (con descuento) o con Mercado Pago por posnet (total sin descuento; solo registra el medio).
- **Estado por producto:** cada `DetallePedido` tiene su `estadoCocina` y `fechaCreacion`; `Pedido.estadoCocina` es el del producto más atrasado. Cocina arma una tarjeta por pedido y estado, con filtros Pendientes (en espera y preparando) y Listos. Lo entregado lo ven el mozo y el repartidor, no cocina.
- **Impresión:** con un ticket abierto, mesas, caja y reparto imprimen solo `.ticket-resultado`.
- **Cocina y reparto:** `GET /pedidos/cocina` va del más antiguo al más nuevo y `GET /pedidos/reparto` excluye mesas en el servidor. `PedidoResponse.fechaCreacion` trae la hora de ingreso. Reparto filtra por Por cobrar, Para entregar y Entregados hoy, y busca por lugar (`coincideLugar`). El repartidor cobra en efectivo o con posnet pedidos de carpa y sombrilla, tanto los `pagaAlEntregar` como los online sin pagar; una mesa da 403.
- **Caja:** lista `GET /pedidos` con filtros de estado, lugar y fecha (también se filtra en el cliente mientras llega la respuesta) y búsqueda por lugar. Un pedido pagado trae `cobro` (lo cobrado, el descuento y el medio). `cierre-dia/` muestra el cierre: total por medio de pago y lo que entrega cada empleado; solo pedidos, los anulados no suman y no guarda si ya se entregó. El pedido para llevar usa `POST /pedidos/lugar/presencial`: «paga ahora» (efectivo o posnet) cobra y entra a cocina; «paga el repartidor» envía `pagaAlEntregar: true` sin `metodoPago`. Nunca se envían importes. Cancelar sin pagar usa `PATCH /{id}/cancelar`; con pago confirmado, `cancelar-pagado` con motivo (anula el pago y queda para devolver). Supervisar mesas reutiliza `/pedidos/mesas`.
- **Errores y confirmaciones:** van en `shared/mensaje-dialog` (`Dialogos`, `ErroresPedido`). Los avisos cortos de éxito, en snackbar, como en Gestión de reservas.

## Pendientes del backend detectados en F.0 (todos resueltos)

1. ~~**`PedidoResponse` no trae la hora**~~ (resuelto en F.6-B): trae `fechaCreacion` (AAAA-MM-DDTHH:mm:ss) y, en un pedido online sin pagar, `vencimientoPago` (creación + 10 minutos). `pedido-model.ts` ya los tiene (F.6).
2. ~~**El cliente no tiene un endpoint para listar sus pedidos**~~ (resuelto en F.6-B): `GET /pedidos/mios` (solo CLIENTE, el cliente sale del token, del más nuevo al más viejo). Un online sin pagar trae `linkPago` mientras no venció. Se usa con `PedidoService.misPedidos()` (F.6).
3. ~~**El cajero no puede listar carpas ni sombrillas**~~ (resuelto): `GET /recursos-carpas` y `GET /recursos-sombrillas` admiten CAJERO.
4. ~~**Seguridad del pedido online**~~ (resuelto en F.6-B): el cliente solo pide con su propio `clienteId` (si no, 403) y solo a una carpa o sombrilla que tenga en una reserva `CONFIRMADA` que incluya el día de hoy (si no, 422).
5. ~~**Descuento por efectivo**~~ (resuelto): quien cobra ve el total con `GET /pedidos/{id}/cotizacion-efectivo`.
