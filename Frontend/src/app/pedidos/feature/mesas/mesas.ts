import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Producto } from '../../../productos/data-access/producto-model';
import { ProductoService } from '../../../productos/data-access/producto-service';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { ResumenCuenta, lineasDePedido } from '../../ui/resumen-cuenta/resumen-cuenta';
import { FiltrosEstado } from '../../ui/filtros-estado/filtros-estado';
import { SelectorProductos, LineaSeleccion } from '../../ui/selector-productos/selector-productos';
import { TarjetaPedido } from '../../ui/tarjeta-pedido/tarjeta-pedido';
import { TicketPedidoVista } from '../../ui/ticket-pedido/ticket-pedido';
import { CuentaMesaService } from '../../data-access/cuenta-mesa-service';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { ErroresPedido, AccionPedido } from '../../data-access/errores-pedido';
import {
  detallesEn,
  EstadoMesa,
  MetodoCobroPedido,
  Pedido,
  TicketPedido,
} from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { INTERVALO_COCINA_MS, INTERVALO_MESAS_MS } from '../../data-access/pedidos.constants';

@Component({
  selector: 'app-mesas',
  imports: [SelectorProductos, ResumenCuenta, TicketPedidoVista, TarjetaPedido, FiltrosEstado],
  templateUrl: './mesas.html',
  styleUrl: './mesas.css',
})
export class Mesas {
  private readonly cuentasApi = inject(CuentaMesaService);
  private readonly pedidosApi = inject(PedidoService);
  private readonly productosApi = inject(ProductoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);
  private readonly cobrosApi = inject(CobroPedidoService);
  private readonly cobroEfectivo = inject(CobroEfectivo);
  private readonly cobroPosnet = inject(CobroPosnet);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly estadoMesas = actualizacionPeriodica(
    () => this.cuentasApi.listarEstados(),
    { intervaloMs: INTERVALO_MESAS_MS },
  );
  protected readonly pedidosListos = actualizacionPeriodica(
    () => this.pedidosApi.pedidosMesaListos(),
    { intervaloMs: INTERVALO_COCINA_MS },
  );
  protected readonly entregados = actualizacionPeriodica(
    () => this.pedidosApi.entregadosDeHoy(),
    { intervaloMs: INTERVALO_COCINA_MS },
  );
  protected readonly vistaPedidos = signal<'LISTOS' | 'ENTREGADOS'>('LISTOS');
  /** Solo lo que está en ese estado: la mesa puede tener otros productos en cocina o ya entregados. */
  private readonly pedidosPorVista = computed(() => ({
    LISTOS: (this.pedidosListos.datos() ?? []).map((pedido) => ({ pedido, detalles: detallesEn(pedido, 'LISTO') })),
    // Cajero, gerente y admin reciben también carpas y sombrillas: acá van solo mesas
    ENTREGADOS: (this.entregados.datos() ?? [])
      .filter((pedido) => pedido.tipoPedido === 'MESA')
      .map((pedido) => ({ pedido, detalles: detallesEn(pedido, 'ENTREGADO') })),
  }));
  protected readonly opcionesPedidos = computed(() => [
    { valor: 'LISTOS' as const, etiqueta: 'Listos para llevar', cantidad: this.pedidosPorVista().LISTOS.length },
    { valor: 'ENTREGADOS' as const, etiqueta: 'Entregados hoy', cantidad: this.pedidosPorVista().ENTREGADOS.length },
  ]);
  protected readonly pedidosVisibles = computed(() => this.pedidosPorVista()[this.vistaPedidos()]);
  protected readonly consultaPedidos = computed(() =>
    this.vistaPedidos() === 'LISTOS' ? this.pedidosListos : this.entregados,
  );
  protected readonly productos = signal<Producto[]>([]);
  protected readonly cargandoProductos = signal(true);
  protected readonly errorProductos = signal(false);
  protected readonly mesaActual = signal<EstadoMesa | null>(null);
  protected readonly cuentaActual = signal<Pedido | null>(null);
  protected readonly seleccion = signal<LineaSeleccion[]>([]);
  protected readonly ticket = signal<TicketPedido | null>(null);
  protected readonly procesando = signal<string | null>(null);
  protected readonly lineasCuenta = computed(() => {
    const cuenta = this.cuentaActual();
    return cuenta ? lineasDePedido(cuenta) : [];
  });
  // Solo informa: con la cuenta abierta no se pide, y al cobrar en efectivo se vuelve a cotizar
  private readonly cuentaPorCobrar = computed(() => {
    const cuenta = this.cuentaActual();
    return cuenta?.cuentaCerrada ? cuenta.publicId : undefined;
  });
  private readonly cotizacion = rxResource({
    params: () => this.cuentaPorCobrar(),
    stream: ({ params }) => this.cobrosApi.cotizarEfectivo(params),
  });
  /** null sin descuento, mientras carga o si falló: la línea no se muestra y se puede cobrar igual. */
  protected readonly precioEfectivo = computed(() => {
    const cotizacion = this.cotizacion.hasValue() ? this.cotizacion.value() : null;
    return cotizacion && cotizacion.descuentoPorcentaje > 0 ? cotizacion : null;
  });
  protected readonly cantidadSeleccionada = computed(() =>
    this.seleccion().reduce((total, linea) => total + linea.cantidad, 0),
  );

  constructor() {
    this.cargarProductos();
  }

  protected cargarProductos(): void {
    this.cargandoProductos.set(true);
    this.errorProductos.set(false);
    this.productosApi.listar({ disponible: true }).subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargandoProductos.set(false);
      },
      error: () => {
        this.errorProductos.set(true);
        this.cargandoProductos.set(false);
      },
    });
  }

  protected estadoDeMesa(mesa: EstadoMesa): string {
    if (!mesa.cuentaPublicId) return 'Libre';
    return mesa.cuentaCerrada ? 'Por cobrar' : 'Cuenta abierta';
  }

  protected async seleccionarMesa(mesa: EstadoMesa): Promise<void> {
    if (this.procesando()) return;
    this.ticket.set(null);
    this.mesaActual.set(mesa);
    this.cuentaActual.set(null);
    this.seleccion.set([]);
    this.procesando.set('cuenta');
    try {
      const cuenta = mesa.cuentaPublicId
        ? await firstValueFrom(this.cuentasApi.cuentaAbierta(mesa.numero))
        : await firstValueFrom(this.cuentasApi.abrirCuenta(mesa.mesaPublicId));
      this.cuentaActual.set(cuenta);
      this.estadoMesas.refrescar();
    } catch (error) {
      this.mesaActual.set(null);
      await this.mostrarError(error, mesa.cuentaPublicId ? 'cuentaMesa' : 'crear');
      this.estadoMesas.refrescar();
    } finally {
      this.procesando.set(null);
    }
  }

  protected volverAMesas(): void {
    this.mesaActual.set(null);
    this.cuentaActual.set(null);
    this.seleccion.set([]);
    this.estadoMesas.refrescar();
  }

  protected async agregarSeleccion(): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || cuenta.cuentaCerrada || this.procesando()) return;
    this.procesando.set('agregar');
    try {
      for (const linea of [...this.seleccion()]) {
        await firstValueFrom(
          this.pedidosApi.agregarDetalle(cuenta.publicId, {
            productoId: linea.producto.publicId,
            cantidad: linea.cantidad,
          }),
        );
        this.seleccion.update((actuales) =>
          actuales.filter((item) => item.producto.publicId !== linea.producto.publicId),
        );
      }
      await this.actualizarCuenta();
      this.estadoMesas.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'agregarProducto');
      await this.actualizarCuenta();
    } finally {
      this.procesando.set(null);
    }
  }

  protected async quitarProducto(detallePublicId: string): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || cuenta.cuentaCerrada || this.procesando()) return;
    const detalle = cuenta.detalles.find((item) => item.publicId === detallePublicId);
    const producto = detalle?.producto.nombre ?? 'este producto';
    if (!(await this.dialogos.confirmar('Quitar producto', `¿Querés quitar ${producto} de la cuenta?`))) return;

    this.procesando.set(detallePublicId);
    try {
      await firstValueFrom(this.pedidosApi.quitarDetalle(detallePublicId));
      await this.actualizarCuenta();
      this.estadoMesas.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'quitarProducto');
      await this.actualizarCuenta();
    } finally {
      this.procesando.set(null);
    }
  }

  protected async cerrarCuenta(): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || cuenta.cuentaCerrada || cuenta.detalles.length === 0 || this.procesando()) return;
    if (!(await this.dialogos.confirmar('Cerrar cuenta', 'La cuenta dejará de aceptar cambios. ¿Querés continuar?'))) return;

    this.procesando.set('cerrar');
    try {
      this.cuentaActual.set(await firstValueFrom(this.cuentasApi.cerrarCuenta(cuenta.publicId)));
      this.estadoMesas.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'cerrarCuenta');
    } finally {
      this.procesando.set(null);
    }
  }

  protected async liberarMesa(): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || cuenta.cuentaCerrada || cuenta.detalles.length > 0 || this.procesando()) return;
    if (!(await this.dialogos.confirmar('Liberar mesa', 'Se descartará la cuenta sin productos y la mesa quedará libre. ¿Querés continuar?'))) return;

    this.procesando.set('liberar');
    try {
      await firstValueFrom(this.cuentasApi.liberarMesa(cuenta.publicId));
      this.volverAMesas();
      this.estadoMesas.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'liberarMesa');
    } finally {
      this.procesando.set(null);
    }
  }

  protected async reabrirCuenta(): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || !cuenta.cuentaCerrada || this.procesando()) return;
    if (!(await this.dialogos.confirmar('Reabrir cuenta', 'La cuenta volverá a aceptar productos. ¿Querés continuar?'))) return;

    this.procesando.set('reabrir');
    try {
      this.cuentaActual.set(await firstValueFrom(this.cuentasApi.reabrirCuenta(cuenta.publicId)));
      this.estadoMesas.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'reabrirCuenta');
    } finally {
      this.procesando.set(null);
    }
  }

  protected async cobrar(medio: MetodoCobroPedido): Promise<void> {
    const cuenta = this.cuentaActual();
    if (!cuenta || !cuenta.cuentaCerrada || this.procesando()) return;
    this.procesando.set('cobrar');
    try {
      const ticket = await (medio === 'EFECTIVO' ? this.cobroEfectivo : this.cobroPosnet).cobrar(cuenta);
      if (ticket) this.mostrarTicket(ticket);
      else await this.actualizarCuenta();
    } finally {
      this.procesando.set(null);
    }
  }

  protected async marcarEntregado(pedido: Pedido): Promise<void> {
    if (this.procesando()) return;
    if (!(await this.dialogos.confirmar('Marcar pedido entregado', `${pedido.ubicacion ?? 'Mesa'}: ¿confirmás la entrega?`))) return;
    this.procesando.set(pedido.publicId);
    try {
      await firstValueFrom(this.pedidosApi.marcarEntregado(pedido.publicId));
      this.pedidosListos.refrescar();
      this.entregados.refrescar();
    } catch (error) {
      await this.mostrarError(error, 'entregar');
      this.pedidosListos.refrescar();
    } finally {
      this.procesando.set(null);
    }
  }

  protected cerrarTicket(): void {
    this.ticket.set(null);
  }

  private mostrarTicket(ticket: TicketPedido): void {
    this.ticket.set(ticket);
    this.mesaActual.set(null);
    this.cuentaActual.set(null);
    this.seleccion.set([]);
    this.estadoMesas.refrescar();
  }

  private async actualizarCuenta(): Promise<void> {
    const mesa = this.mesaActual();
    if (!mesa) return;
    try {
      this.cuentaActual.set(await firstValueFrom(this.cuentasApi.cuentaAbierta(mesa.numero)));
    } catch (error) {
      this.cuentaActual.set(null);
      await this.mostrarError(error, 'cuentaMesa');
    }
  }

  private async mostrarError(error: unknown, accion: AccionPedido): Promise<void> {
    if (!(error instanceof HttpErrorResponse)) throw error;
    await this.errores.mostrar(error, accion);
  }
}
