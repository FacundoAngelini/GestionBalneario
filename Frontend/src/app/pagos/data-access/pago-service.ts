import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { FiltrosPagos, Pagina, PagoDetalle, PagoResumen, TAMANIO_PAGINA } from './pago-model';

/**
 * Listado y detalle de pagos (C.7): ADMIN y GERENTE ven todos, ADMINISTRACION los de reservas y CAJERO los de
 * pedidos. El alcance lo aplica el backend; sin tipo, a cada rol le devuelve lo que puede ver.
 */
@Service()
export class PagoService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/pagos`;

  listar(filtros: FiltrosPagos, pagina: number, tamanio = TAMANIO_PAGINA) {
    let params = new HttpParams().set('pagina', pagina).set('tamanio', tamanio);
    if (filtros.fechaDesde) params = params.set('fechaDesde', filtros.fechaDesde);
    if (filtros.fechaHasta) params = params.set('fechaHasta', filtros.fechaHasta);
    if (filtros.tipo) params = params.set('tipo', filtros.tipo);
    if (filtros.metodo) params = params.set('metodo', filtros.metodo);
    if (filtros.estado) params = params.set('estado', filtros.estado);
    return this.http.get<Pagina<PagoResumen>>(this.apiUrl, { params });
  }

  detalle(publicId: string) {
    return this.http.get<PagoDetalle>(`${this.apiUrl}/${publicId}/detalle`);
  }
}
