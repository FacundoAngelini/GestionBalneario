import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, Service } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { firstValueFrom } from 'rxjs';
import { formatoPrecio } from '../../../core/utils/moneda';
import { CobroPedidoService } from '../../data-access/cobro-pedido-service';
import { ErroresPedido } from '../../data-access/errores-pedido';
import {
  codigoPedido,
  CotizacionEfectivo,
  ETIQUETA_TIPO_PEDIDO,
  Pedido,
  TicketPedido,
} from '../../data-access/pedido-model';
import { lineasDePedido, ResumenCuenta } from '../resumen-cuenta/resumen-cuenta';

export interface DatosCobroEfectivo {
  pedido: Pedido;
  cotizacion: CotizacionEfectivo;
}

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
  protected readonly cotizacion = computed(() => this.data.cotizacion);

  protected cerrar(resultado: boolean): void {
    this.dialogRef.close(resultado);
  }
}

/**
 * Cotiza en el servidor, confirma y llama a POST /pedidos/{id}/cobrar-efectivo. Devuelve el ticket,
 * o null si se canceló o falló (conviene recargar).
 */
@Service()
export class CobroEfectivo {
  private readonly dialog = inject(MatDialog);
  private readonly cobroService = inject(CobroPedidoService);
  private readonly errores = inject(ErroresPedido);

  async cobrar(pedido: Pedido): Promise<TicketPedido | null> {
    try {
      const cotizacion = await firstValueFrom(this.cobroService.cotizarEfectivo(pedido.publicId));
      const referencia = this.dialog.open<ConfirmarCobroEfectivo, DatosCobroEfectivo, boolean>(
        ConfirmarCobroEfectivo,
        {
          data: { pedido, cotizacion },
          width: 'min(480px, calc(100vw - 2rem))',
          maxWidth: 'calc(100vw - 2rem)',
        },
      );
      const confirmado = await firstValueFrom(referencia.afterClosed());
      if (confirmado !== true) return null;
      return await firstValueFrom(this.cobroService.cobrarEfectivo(pedido.publicId));
    } catch (e) {
      if (!(e instanceof HttpErrorResponse)) throw e;
      await this.errores.mostrar(e, 'cobrar');
      return null;
    }
  }
}
