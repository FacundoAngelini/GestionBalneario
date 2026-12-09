import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { DevolucionCliente, EstadoDevolucion, PagoADevolver, RegistrarDevolucion } from './pago-a-devolver-model';

/**
 * Pagos a devolver. listar y registrarDevolucion: solo ADMIN y GERENTE (la devolución se hace a mano; acá solo se
 * registra). misDevoluciones: el cliente logueado (C.6c); el backend lo toma del token.
 */
@Service()
export class PagoADevolverService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/pagos/a-devolver`;

  /** PENDIENTE: del más viejo al más nuevo. DEVUELTO: la devolución más reciente primero. */
  listar(estado: EstadoDevolucion) {
    return this.http.get<PagoADevolver[]>(this.apiUrl, { params: new HttpParams().set('estado', estado) });
  }

  registrarDevolucion(publicId: string, datos: RegistrarDevolucion) {
    return this.http.put<PagoADevolver>(`${this.apiUrl}/${publicId}/devolucion`, datos);
  }

  /** Las del cliente logueado, de reservas y pedidos, la más nueva primero. */
  misDevoluciones() {
    return this.http.get<DevolucionCliente[]>(`${this.apiUrl}/mios`);
  }
}
