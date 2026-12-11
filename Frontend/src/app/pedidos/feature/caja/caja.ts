import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { aIso, desdeIso, hoyIso } from '../../../core/utils/fechas';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { ErroresPedido } from '../../data-access/errores-pedido';
import {
  coincideLugar,
  EstadoPedido,
  ETIQUETA_ESTADO_PEDIDO,
  ETIQUETA_TIPO_PEDIDO,
  MAX_MOTIVO_CANCELACION,
  MetodoCobroPedido,
  MIN_MOTIVO_CANCELACION,
  Pedido,
  PedidoPresencialResponse,
  TicketPedido,
  TipoPedido,
} from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_CAJA_MS } from '../../data-access/pedidos.constants';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { TarjetaPedido } from '../../ui/tarjeta-pedido/tarjeta-pedido';
import { TicketPedidoVista } from '../../ui/ticket-pedido/ticket-pedido';
import { CierreDelDia } from './cierre-dia/cierre-dia';
import { NuevoPedidoLlevar } from './nuevo-pedido-llevar/nuevo-pedido-llevar';

type Vista = 'lista' | 'nuevo' | 'cierre';

/** Mostrador: ve pedidos de cualquier lugar, cobra, cancela, carga pedidos para llevar y hace el cierre del día. */
@Component({
  selector: 'app-caja',
  imports: [RouterLink, TarjetaPedido, TicketPedidoVista, NuevoPedidoLlevar, CierreDelDia, MatDatepickerModule],
  // Mismo calendario que Pagos y el catálogo
  providers: [provideNativeDateAdapter(), { provide: MAT_DATE_LOCALE, useValue: 'es-AR' }],
  templateUrl: './caja.html',
  styleUrl: './caja.css',
})
export class Caja {
  private readonly pedidosApi = inject(PedidoService);
  private readonly cobroApi = inject(CobroPedidoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);
  private readonly cobroEfectivo = inject(CobroEfectivo);
  private readonly cobroPosnet = inject(CobroPosnet);

  protected readonly estados = Object.entries(ETIQUETA_ESTADO_PEDIDO) as [EstadoPedido, string][];
  protected readonly tipos = Object.entries(ETIQUETA_TIPO_PEDIDO) as [TipoPedido, string][];
  protected readonly minMotivo = MIN_MOTIVO_CANCELACION;
  protected readonly maxMotivo = MAX_MOTIVO_CANCELACION;

  protected readonly vista = signal<Vista>('lista');
  protected readonly filtroEstado = signal<EstadoPedido | ''>('');
  protected readonly filtroTipo = signal<TipoPedido | ''>('');
  protected readonly filtroFecha = signal(hoyIso());
  protected readonly fechaElegida = computed(() => desdeIso(this.filtroFecha()));
  /** Los pedidos son siempre del día en que se cargan: no hay futuros. */
  protected readonly fechaMaxima = desdeIso(hoyIso());
  // En pantallas chicas, el calendario se muestra en un modal (como en el catálogo)
  protected readonly esMovil =
    typeof window !== 'undefined' && window.matchMedia?.('(max-width: 40rem)').matches;
  protected readonly busqueda = signal('');
  protected readonly ticket = signal<TicketPedido | null>(null);
  protected readonly procesando = signal<string | null>(null);
  /** Pedido pagado que se está por cancelar (pide motivo). */
  protected readonly cancelandoPagado = signal<string | null>(null);
  protected readonly motivo = signal('');

  protected readonly pedidos = actualizacionPeriodica(
    () =>
      this.pedidosApi.listar({
        estadoPedido: this.filtroEstado() || undefined,
        tipoPedido: this.filtroTipo() || undefined,
        fecha: this.filtroFecha() || undefined,
      }),
    { intervaloMs: INTERVALO_CAJA_MS, activa: computed(() => this.vista() === 'lista') },
  );

  /** Se filtra también acá: si hay una consulta en curso, la lista vieja no debe mostrarse con el filtro nuevo. */
  protected readonly visibles = computed(() => {
    const estado = this.filtroEstado();
    const tipo = this.filtroTipo();
    const fecha = this.filtroFecha();
    return (this.pedidos.datos() ?? [])
      .filter((p) => (!estado || p.estadoPedido === estado) && (!tipo || p.tipoPedido === tipo) && (!fecha || p.fechaPedido === fecha))
      .filter((p) => coincideLugar(p.ubicacion, this.busqueda()))
      .sort((a, b) => b.fechaCreacion.localeCompare(a.fechaCreacion));
  });

  protected readonly motivoValido = computed(() => {
    const largo = this.motivo().trim().length;
    return largo >= MIN_MOTIVO_CANCELACION && largo <= MAX_MOTIVO_CANCELACION;
  });

  protected esMesaAbierta(pedido: Pedido): boolean {
    return pedido.tipoPedido === 'MESA' && !pedido.cuentaCerrada;
  }

  protected puedeCobrar(pedido: Pedido): boolean {
    return pedido.estadoPedido === 'PENDIENTE_PAGO' && !this.esMesaAbierta(pedido);
  }

  protected puedeCancelar(pedido: Pedido): boolean {
    return pedido.estadoPedido === 'PENDIENTE_PAGO' && !this.esMesaAbierta(pedido);
  }

  protected puedeCancelarPagado(pedido: Pedido): boolean {
    return pedido.estadoPedido === 'CONFIRMADO';
  }

  protected tieneTicket(pedido: Pedido): boolean {
    return pedido.estadoPedido === 'CONFIRMADO' || pedido.estadoPedido === 'ENTREGADO';
  }

  protected cambiarFiltro<T>(senal: { set(valor: T): void }, evento: Event): void {
    senal.set((evento.target as HTMLInputElement | HTMLSelectElement).value as T);
    this.pedidos.refrescar();
  }

  protected elegirFecha(fecha: Date | null): void {
    this.filtroFecha.set(fecha ? aIso(fecha) : '');
    this.pedidos.refrescar();
  }

  protected buscar(evento: Event): void {
    this.busqueda.set((evento.target as HTMLInputElement).value);
  }

  protected limpiarFiltros(): void {
    this.busqueda.set('');
    this.filtroEstado.set('');
    this.filtroTipo.set('');
    this.filtroFecha.set('');
    this.pedidos.refrescar();
  }

  protected async cobrar(pedido: Pedido, medio: MetodoCobroPedido): Promise<void> {
    if (this.procesando() || !this.puedeCobrar(pedido)) return;
    this.procesando.set(pedido.publicId);
    try {
      const ticket = await (medio === 'EFECTIVO' ? this.cobroEfectivo : this.cobroPosnet).cobrar(pedido);
      if (ticket) this.ticket.set(ticket);
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }

  protected async verTicket(pedido: Pedido): Promise<void> {
    if (this.procesando()) return;
    this.procesando.set(pedido.publicId);
    try {
      this.ticket.set(await firstValueFrom(this.cobroApi.ticket(pedido.publicId)));
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, 'ticket');
    } finally {
      this.procesando.set(null);
    }
  }

  protected async cancelar(pedido: Pedido): Promise<void> {
    if (this.procesando() || !this.puedeCancelar(pedido)) return;
    if (!(await this.dialogos.confirmar('Cancelar pedido', `${pedido.ubicacion ?? 'Pedido'}: ¿querés cancelarlo? No se puede deshacer.`, 'Cancelar pedido'))) return;
    await this.ejecutar(pedido, () => this.pedidosApi.cancelar(pedido.publicId), 'cancelar');
  }

  protected pedirMotivo(pedido: Pedido): void {
    this.motivo.set('');
    this.cancelandoPagado.set(this.cancelandoPagado() === pedido.publicId ? null : pedido.publicId);
  }

  protected escribirMotivo(evento: Event): void {
    this.motivo.set((evento.target as HTMLTextAreaElement).value);
  }

  protected async cancelarPagado(pedido: Pedido): Promise<void> {
    if (this.procesando() || !this.puedeCancelarPagado(pedido) || !this.motivoValido()) return;
    if (!(await this.dialogos.confirmar('Cancelar pedido pagado', `${pedido.ubicacion ?? 'Pedido'}: el pago se anula y queda para devolver. ¿Confirmás?`, 'Anular pago'))) return;
    const motivo = this.motivo().trim();
    const ok = await this.ejecutar(pedido, () => this.pedidosApi.cancelarPagado(pedido.publicId, motivo), 'cancelarPagado');
    if (ok) this.cancelandoPagado.set(null);
  }

  protected async pedidoCreado(respuesta: PedidoPresencialResponse): Promise<void> {
    this.ticket.set(respuesta.ticket);
    this.vista.set('lista');
    this.pedidos.refrescar();
    // El formulario es más largo que la lista: sin subir, el aviso deja la página en blanco y el ticket no se ve
    window.scrollTo({ top: 0, behavior: 'instant' });
    if (!respuesta.ticket) {
      await this.dialogos.avisar('info', 'Pedido cargado', 'El pedido entró a cocina. Lo cobra el repartidor al entregar.');
    }
  }

  protected cerrarTicket(): void {
    this.ticket.set(null);
  }

  private async ejecutar(
    pedido: Pedido,
    llamada: () => ReturnType<PedidoService['cancelar']>,
    accion: 'cancelar' | 'cancelarPagado',
  ): Promise<boolean> {
    this.procesando.set(pedido.publicId);
    try {
      await firstValueFrom(llamada());
      return true;
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, accion);
      return false;
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }
}
