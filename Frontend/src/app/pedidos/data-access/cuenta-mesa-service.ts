import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { EstadoMesa, Mesa, Pedido } from './pedido-model';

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

  /** Mesas con su cuenta pendiente, filtradas en el servidor. */
  listarEstados() {
    return this.http.get<EstadoMesa[]>(`${this.pedidosUrl}/mesas`);
  }

  /** Abre una cuenta vacía; un conflicto indica que otro mozo ya ocupó la mesa. */
  abrirCuenta(mesaPublicId: string) {
    return this.http.post<Pedido>(`${this.pedidosUrl}/mesa/${mesaPublicId}/cuenta`, {});
  }

  /** Cuenta sin cobrar de la mesa, esté cerrada o no. 404 si la mesa no tiene cuenta abierta. */
  cuentaAbierta(numero: number) {
    return this.http.get<Pedido>(`${this.pedidosUrl}/mesa/${numero}`);
  }

  /** Desde ahí no acepta ni quita productos; devuelve la precuenta. */
  cerrarCuenta(pedidoPublicId: string) {
    return this.http.patch<Pedido>(`${this.pedidosUrl}/${pedidoPublicId}/cerrar-cuenta`, {});
  }

  /** Descarta una cuenta abierta sin productos y deja la mesa libre. */
  liberarMesa(pedidoPublicId: string) {
    return this.http.patch<void>(`${this.pedidosUrl}/${pedidoPublicId}/liberar-mesa`, {});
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
