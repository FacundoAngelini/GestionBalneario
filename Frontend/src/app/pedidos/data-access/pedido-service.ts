import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { Pedido } from './pedido-model';

@Service()
export class PedidoService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/pedidos`;

  /** Personal o cliente dueño del pedido (esDuenioDelPedido). */
  obtener(publicId: string) {
    return this.http.get<Pedido>(`${this.apiUrl}/${publicId}`);
  }
}
