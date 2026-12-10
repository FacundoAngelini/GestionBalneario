import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { formatoPrecio } from '../../../core/utils/moneda';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { AccionPedido, ErroresPedido } from '../../data-access/errores-pedido';
import { Pedido, TicketPedido, partirUbicacion } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_REPARTO_MS } from '../../data-access/pedidos.constants';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { TicketPedidoVista } from '../../ui/ticket-pedido/ticket-pedido';

/** Reparto en la playa: solo carpas y sombrillas (el servidor no envía mesas). Entrega y cobra, no carga pedidos. */
@Component({
  selector: 'app-reparto',
  imports: [TicketPedidoVista],
  templateUrl: './reparto.html',
  styleUrl: './reparto.css',
})
export class Reparto {
  private readonly pedidosApi = inject(PedidoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);
  private readonly cobroEfectivo = inject(CobroEfectivo);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly partirUbicacion = partirUbicacion;
  protected readonly pedidos = actualizacionPeriodica(() => this.pedidosApi.reparto(), {
    intervaloMs: INTERVALO_REPARTO_MS,
  });
  protected readonly ticket = signal<TicketPedido | null>(null);
  protected readonly procesando = signal<string | null>(null);

  /** Paga al entregar y todavía no se cobró. */
  protected debeCobrarse(pedido: Pedido): boolean {
    return pedido.pagaAlEntregar && pedido.estadoPedido === 'PENDIENTE_PAGO';
  }

  protected async cobrar(pedido: Pedido): Promise<void> {
    if (this.procesando() || !this.debeCobrarse(pedido)) return;
    this.procesando.set(pedido.publicId);
    try {
      const ticket = await this.cobroEfectivo.cobrar(pedido);
      if (ticket) this.ticket.set(ticket);
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }

  protected async entregar(pedido: Pedido): Promise<void> {
    if (this.procesando() || this.debeCobrarse(pedido)) return;
    if (!(await this.dialogos.confirmar('Marcar pedido entregado', `${pedido.ubicacion ?? 'Pedido'}: ¿lo dejaste en destino?`))) return;
    this.procesando.set(pedido.publicId);
    try {
      await firstValueFrom(this.pedidosApi.marcarEntregado(pedido.publicId));
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, 'entregar' satisfies AccionPedido);
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }

  protected cerrarTicket(): void {
    this.ticket.set(null);
  }
}
