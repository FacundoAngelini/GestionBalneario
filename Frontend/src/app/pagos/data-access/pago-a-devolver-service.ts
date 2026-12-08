import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { EstadoDevolucion, PagoADevolver, RegistrarDevolucion } from './pago-a-devolver-model';

/** Pagos a devolver: solo ADMIN y GERENTE. La devolución se hace a mano; acá solo se registra. */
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
}
