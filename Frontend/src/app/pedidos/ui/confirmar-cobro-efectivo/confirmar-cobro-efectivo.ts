import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, Service } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { firstValueFrom } from 'rxjs';
import { formatoPrecio } from '../../../core/utils/moneda';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { ErroresPedido } from '../../data-access/errores-pedido';
import { codigoPedido, ETIQUETA_TIPO_PEDIDO, Pedido, TicketPedido } from '../../data-access/pedido-model';
import { lineasDePedido, ResumenCuenta } from '../resumen-cuenta/resumen-cuenta';

export interface DatosCobroEfectivo {
  pedido: Pedido;
  /**
   * Porcentaje del descuento por efectivo, si la pantalla lo conoce. Hoy cajero, mozo y repartidor no pueden
   * leerlo (GET /configuracion/pagos): con null se avisa que el total final sale en el ticket.
   */
  descuentoPorcentaje: number | null;
}

/** Total con el descuento por efectivo, redondeado a centavos como en Gestión de reservas. */
export const totalConDescuento = (total: number, porcentaje: number): number =>
  Math.round(total * (100 - porcentaje)) / 100;

/** Diálogo que confirma un cobro en efectivo. Devuelve true si se confirma. Se abre con CobroEfectivo. */
@Component({
  selector: 'app-confirmar-cobro-efectivo',
  imports: [MatDialogModule, MatButtonModule, MatIconModule, ResumenCuenta],
  templateUrl: './confirmar-cobro-efectivo.html',
  styleUrl: './confirmar-cobro-efectivo.css',
})
export class ConfirmarCobroEfectivo {
  protected readonly data = inject<DatosCobroEfectivo>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<ConfirmarCobroEfectivo, boolean>>(MatDialogRef);

  protected readonly formatoPrecio = formatoPrecio;
  protected readonly lineas = lineasDePedido(this.data.pedido);
  protected readonly lugar = this.data.pedido.ubicacion ?? ETIQUETA_TIPO_PEDIDO[this.data.pedido.tipoPedido];
  protected readonly codigo = codigoPedido(this.data.pedido.publicId);
  protected readonly conDescuento = computed(() => {
    const porcentaje = this.data.descuentoPorcentaje;
    return porcentaje && porcentaje > 0 ? totalConDescuento(this.data.pedido.total, porcentaje) : null;
  });

  protected cerrar(resultado: boolean): void {
    this.dialogRef.close(resultado);
  }
}

/**
 * Cobro en efectivo con confirmación: abre el diálogo, llama a POST /pedidos/{id}/cobrar-efectivo y, si falla,
 * muestra el error en mensaje-dialog. Devuelve el ticket, o null si se canceló o falló (conviene recargar).
 */
@Service()
export class CobroEfectivo {
  private readonly dialog = inject(MatDialog);
  private readonly cobroService = inject(CobroPedidoService);
  private readonly errores = inject(ErroresPedido);

  async cobrar(pedido: Pedido, descuentoPorcentaje: number | null = null): Promise<TicketPedido | null> {
    const referencia = this.dialog.open<ConfirmarCobroEfectivo, DatosCobroEfectivo, boolean>(ConfirmarCobroEfectivo, {
      data: { pedido, descuentoPorcentaje },
      width: 'min(480px, calc(100vw - 2rem))',
      maxWidth: 'calc(100vw - 2rem)',
    });
    const confirmado = await firstValueFrom(referencia.afterClosed());
    if (confirmado !== true) return null;

    try {
      return await firstValueFrom(this.cobroService.cobrarEfectivo(pedido.publicId));
    } catch (e) {
      await this.errores.mostrar(e as HttpErrorResponse, 'cobrar');
      return null;
    }
  }
}
