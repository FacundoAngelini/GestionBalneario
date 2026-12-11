import { HttpErrorResponse } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { formatoPrecio } from '../../core/utils/moneda';
import { Dialogos } from '../../shared/mensaje-dialog/dialogos';
import { CobroPedidoService } from './cobro-pedido-service';
import { ErroresPedido } from './errores-pedido';
import { Pedido, TicketPedido } from './pedido-model';

/**
 * Cobro con el posnet de Mercado Pago: el pago se hace en el posnet y acá solo se registra, por el total sin
 * descuento. Devuelve el ticket, o null si se canceló o falló (conviene recargar).
 */
@Service()
export class CobroPosnet {
  private readonly cobroApi = inject(CobroPedidoService);
  private readonly dialogos = inject(Dialogos);
  private readonly errores = inject(ErroresPedido);

  async cobrar(pedido: Pedido): Promise<TicketPedido | null> {
    const mensaje = `${pedido.ubicacion ?? 'Pedido'}: ${formatoPrecio(pedido.total)}, sin descuento. Confirmá solo si el posnet aprobó el pago.`;
    if (!(await this.dialogos.confirmar('Cobrar con Mercado Pago', mensaje, 'Confirmar cobro'))) return null;
    try {
      return await firstValueFrom(this.cobroApi.cobrarPosnet(pedido.publicId));
    } catch (error) {
      if (!(error instanceof HttpErrorResponse)) throw error;
      await this.errores.mostrar(error, 'cobrar');
      return null;
    }
  }
}
