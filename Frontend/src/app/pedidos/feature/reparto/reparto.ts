import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { CobroPosnet } from '../../data-access/cobro-posnet';
import { AccionPedido, ErroresPedido } from '../../data-access/errores-pedido';
import { coincideLugar, MetodoCobroPedido, Pedido, TicketPedido } from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_REPARTO_MS } from '../../data-access/pedidos.constants';
import { CobroEfectivo } from '../../ui/confirmar-cobro-efectivo/confirmar-cobro-efectivo';
import { FiltrosEstado } from '../../ui/filtros-estado/filtros-estado';
import { TarjetaPedido } from '../../ui/tarjeta-pedido/tarjeta-pedido';
import { TicketPedidoVista } from '../../ui/ticket-pedido/ticket-pedido';

type Filtro = 'POR_COBRAR' | 'PARA_ENTREGAR' | 'ENTREGADOS';

/** Reparto en la playa: solo carpas y sombrillas (el servidor no envía mesas). Entrega y cobra, no carga pedidos. */
@Component({
  selector: 'app-reparto',
  imports: [TicketPedidoVista, TarjetaPedido, FiltrosEstado],
  templateUrl: './reparto.html',
  styleUrl: './reparto.css',
})
export class Reparto {
  private readonly pedidosApi = inject(PedidoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);
  private readonly cobroEfectivo = inject(CobroEfectivo);
  private readonly cobroPosnet = inject(CobroPosnet);

  protected readonly pedidos = actualizacionPeriodica(() => this.pedidosApi.reparto(), {
    intervaloMs: INTERVALO_REPARTO_MS,
  });
  protected readonly entregados = actualizacionPeriodica(() => this.pedidosApi.entregadosDeHoy(), {
    intervaloMs: INTERVALO_REPARTO_MS,
  });
  protected readonly filtro = signal<Filtro>('POR_COBRAR');
  protected readonly busqueda = signal('');
  private readonly porFiltro = computed<Record<Filtro, Pedido[]>>(() => {
    const listos = this.pedidos.datos() ?? [];
    return {
      POR_COBRAR: listos.filter((p) => this.debeCobrarse(p)),
      PARA_ENTREGAR: listos.filter((p) => !this.debeCobrarse(p)),
      // Cajero, gerente y admin reciben también las mesas: acá no van
      ENTREGADOS: (this.entregados.datos() ?? []).filter((p) => p.tipoPedido !== 'MESA'),
    };
  });
  protected readonly filtros = computed(() => [
    { valor: 'POR_COBRAR' as const, etiqueta: 'Por cobrar', cantidad: this.porFiltro().POR_COBRAR.length },
    { valor: 'PARA_ENTREGAR' as const, etiqueta: 'Para entregar', cantidad: this.porFiltro().PARA_ENTREGAR.length },
    { valor: 'ENTREGADOS' as const, etiqueta: 'Entregados hoy', cantidad: this.porFiltro().ENTREGADOS.length },
  ]);
  protected readonly visibles = computed(() =>
    this.porFiltro()[this.filtro()].filter((p) => coincideLugar(p.ubicacion, this.busqueda())),
  );
  protected readonly consulta = computed(() => (this.filtro() === 'ENTREGADOS' ? this.entregados : this.pedidos));
  protected readonly ticket = signal<TicketPedido | null>(null);
  protected readonly procesando = signal<string | null>(null);

  /** Paga al entregar y todavía no se cobró. */
  protected debeCobrarse(pedido: Pedido): boolean {
    return pedido.pagaAlEntregar && pedido.estadoPedido === 'PENDIENTE_PAGO';
  }

  protected buscar(evento: Event): void {
    this.busqueda.set((evento.target as HTMLInputElement).value);
  }

  protected async cobrar(pedido: Pedido, medio: MetodoCobroPedido): Promise<void> {
    if (this.procesando() || !this.debeCobrarse(pedido)) return;
    this.procesando.set(pedido.publicId);
    try {
      const ticket = await (medio === 'EFECTIVO' ? this.cobroEfectivo : this.cobroPosnet).cobrar(pedido);
      if (ticket) {
        this.ticket.set(ticket);
        this.filtro.set('PARA_ENTREGAR'); // ya cobrado, lo que sigue es entregarlo
      }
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
      this.entregados.refrescar();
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
