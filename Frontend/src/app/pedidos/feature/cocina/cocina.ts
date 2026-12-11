import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { ErroresPedido } from '../../data-access/errores-pedido';
import {
  DetallePedido,
  detallesEn,
  ETIQUETA_ESTADO_COCINA,
  EstadoCocina,
  horaDe,
  Pedido,
  minutosDesde,
} from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_COCINA_MS } from '../../data-access/pedidos.constants';
import { FiltrosEstado } from '../../ui/filtros-estado/filtros-estado';

type Filtro = 'PENDIENTES' | 'LISTOS';

/** Los productos de un pedido que están en el mismo estado. Una mesa puede dar más de una tarjeta. */
interface TarjetaCocina {
  clave: string;
  pedido: Pedido;
  estado: EstadoCocina;
  detalles: DetallePedido[];
  /** Cuándo se cargó el más viejo de estos productos. */
  desde: string;
}

/** Tablero de cocina: solo informa el avance (preparando / listo). Lo entregado lo ven el mozo y el repartidor. */
@Component({
  selector: 'app-cocina',
  imports: [FiltrosEstado],
  templateUrl: './cocina.html',
  styleUrl: './cocina.css',
})
export class Cocina {
  private readonly pedidosApi = inject(PedidoService);
  private readonly errores = inject(ErroresPedido);
  private readonly dialogos = inject(Dialogos);

  protected readonly pedidos = actualizacionPeriodica(() => this.pedidosApi.cocina(), {
    intervaloMs: INTERVALO_COCINA_MS,
  });

  protected readonly filtro = signal<Filtro>('PENDIENTES');
  protected readonly procesando = signal<string | null>(null);
  protected readonly etiqueta = ETIQUETA_ESTADO_COCINA;
  protected readonly horaDe = horaDe;

  private readonly tarjetas = computed<Record<Filtro, TarjetaCocina[]>>(() => {
    const enCocina = this.pedidos.datos() ?? [];
    return {
      PENDIENTES: this.armar(enCocina, ['PENDIENTE', 'PREPARANDO']),
      LISTOS: this.armar(enCocina, ['LISTO']),
    };
  });

  protected readonly filtros = computed(() => [
    { valor: 'PENDIENTES' as const, etiqueta: 'Pendientes', cantidad: this.tarjetas().PENDIENTES.length },
    { valor: 'LISTOS' as const, etiqueta: 'Listos', cantidad: this.tarjetas().LISTOS.length },
  ]);
  protected readonly visibles = computed(() => this.tarjetas()[this.filtro()]);

  protected antiguedad(tarjeta: TarjetaCocina): string {
    const minutos = minutosDesde(tarjeta.desde);
    if (minutos < 1) return 'recién llegó';
    if (minutos < 60) return `hace ${minutos} min`;
    return `hace ${Math.floor(minutos / 60)} h ${minutos % 60} min`;
  }

  protected async preparando(pedido: Pedido): Promise<void> {
    await this.cambiar(pedido, () => this.pedidosApi.marcarPreparando(pedido.publicId));
  }

  protected async listo(pedido: Pedido): Promise<void> {
    const lugar = pedido.ubicacion ?? 'el pedido';
    if (!(await this.dialogos.confirmar('Marcar pedido listo', `${lugar}: ¿ya está listo para entregar?`))) return;
    await this.cambiar(pedido, () => this.pedidosApi.marcarListo(pedido.publicId));
  }

  /** Una tarjeta por pedido y estado, de la más vieja a la más nueva. */
  private armar(pedidos: Pedido[], estados: EstadoCocina[]): TarjetaCocina[] {
    return pedidos
      .flatMap((pedido) =>
        estados.map((estado) => {
          const detalles = detallesEn(pedido, estado);
          const desde = detalles.map((d) => d.fechaCreacion).sort()[0] ?? pedido.fechaCreacion;
          return { clave: `${pedido.publicId}-${estado}`, pedido, estado, detalles, desde };
        }),
      )
      .filter((tarjeta) => tarjeta.detalles.length > 0)
      .sort((a, b) => a.desde.localeCompare(b.desde));
  }

  private async cambiar(pedido: Pedido, accion: () => ReturnType<PedidoService['marcarListo']>): Promise<void> {
    if (this.procesando()) return;
    this.procesando.set(pedido.publicId);
    try {
      await firstValueFrom(accion());
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, 'cambiarEstadoCocina');
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }
}
