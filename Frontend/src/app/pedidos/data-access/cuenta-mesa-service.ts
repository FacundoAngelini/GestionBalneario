import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { Mesa, Pedido } from './pedido-model';

/**
 * Mesas y cuenta de mesa (MOZO, CAJERO, GERENTE, ADMIN). Abrir la cuenta y agregar o quitar productos
 * están en PedidoService (crearMesa, agregarDetalle, quitarDetalle); cobrarla, en CobroPedidoService.
 */
@Service()
export class CuentaMesaService {
  private readonly http = inject(HttpClient);
  private readonly pedidosUrl = `${environment.apiUrl}/pedidos`;
  private readonly mesasUrl = `${environment.apiUrl}/recursos-mesas`;

  /** Las mesas del salón (1 a 50). */
  listarMesas() {
    return this.http.get<Mesa[]>(this.mesasUrl);
  }

  /** Cuenta sin cobrar de la mesa, esté cerrada o no. 404 si la mesa no tiene cuenta abierta. */
  cuentaAbierta(numero: number) {
    return this.http.get<Pedido>(`${this.pedidosUrl}/mesa/${numero}`);
  }

  /** Desde ahí no acepta ni quita productos; devuelve la precuenta. */
  cerrarCuenta(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.pedidosUrl}/${pedidoPublicId}/cerrar-cuenta`, {});
  }

  /** Vuelve a aceptar productos en una cuenta cerrada sin cobrar. */
  reabrirCuenta(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.pedidosUrl}/${pedidoPublicId}/reabrir-cuenta`, {});
  }

  /** Todas las cuentas de la mesa, la más nueva primero. Fecha opcional (AAAA-MM-DD). */
  historial(numero: number, fecha?: string) {
    const params = fecha ? new HttpParams().set('fecha', fecha) : undefined;
    return this.http.get<Pedido[]>(`${this.pedidosUrl}/mesa/${numero}/historial`, { params });
  }
}
