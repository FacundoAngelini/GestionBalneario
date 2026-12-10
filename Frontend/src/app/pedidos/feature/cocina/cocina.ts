import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Dialogos } from '../../../shared/mensaje-dialog/dialogos';
import { actualizacionPeriodica } from '../../data-access/actualizacion-periodica';
import { AccionPedido, ErroresPedido } from '../../data-access/errores-pedido';
import {
  CLASE_ESTADO_COCINA,
  ETIQUETA_ESTADO_COCINA,
  EstadoCocina,
  Pedido,
  minutosDesde,
} from '../../data-access/pedido-model';
import { PedidoService } from '../../data-access/pedido-service';
import { INTERVALO_COCINA_MS } from '../../data-access/pedidos.constants';

/** Tablero de cocina: solo informa el avance (preparando / listo); no cobra ni modifica productos. */
@Component({
  selector: 'app-cocina',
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
  protected readonly procesando = signal<string | null>(null);
  protected readonly etiqueta = ETIQUETA_ESTADO_COCINA;
  protected readonly clase = CLASE_ESTADO_COCINA;

  protected estado(pedido: Pedido): EstadoCocina {
    return pedido.estadoCocina ?? 'PENDIENTE';
  }

  protected antiguedad(pedido: Pedido): string {
    const minutos = minutosDesde(pedido.fechaCreacion);
    return minutos < 1 ? 'Recién llegó' : `Hace ${minutos} min`;
  }

  protected hora(pedido: Pedido): string {
    return new Date(pedido.fechaCreacion).toLocaleTimeString('es-AR', {
      hour: '2-digit',
      minute: '2-digit',
    });
  }

  protected async preparando(pedido: Pedido): Promise<void> {
    await this.cambiar(pedido, () => this.pedidosApi.marcarPreparando(pedido.publicId));
  }

  protected async listo(pedido: Pedido): Promise<void> {
    const lugar = pedido.ubicacion ?? 'el pedido';
    if (!(await this.dialogos.confirmar('Marcar pedido listo', `${lugar}: ¿ya está listo para entregar?`))) return;
    await this.cambiar(pedido, () => this.pedidosApi.marcarListo(pedido.publicId));
  }

  private async cambiar(pedido: Pedido, accion: () => ReturnType<PedidoService['marcarListo']>): Promise<void> {
    if (this.procesando()) return;
    this.procesando.set(pedido.publicId);
    try {
      await firstValueFrom(accion());
    } catch (error) {
      await this.mostrarError(error, 'cambiarEstadoCocina');
    } finally {
      this.procesando.set(null);
      this.pedidos.refrescar();
    }
  }

  private async mostrarError(error: unknown, accion: AccionPedido): Promise<void> {
    if (!(error instanceof HttpErrorResponse)) throw error;
    await this.errores.mostrar(error, accion);
  }
}
