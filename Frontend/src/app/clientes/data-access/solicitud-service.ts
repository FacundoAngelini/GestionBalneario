import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { EstadoSolicitud, SolicitudCliente, TipoSolicitud } from './solicitud-model';

/** Solicitudes de los clientes: solo ADMIN, GERENTE y ADMINISTRACION (SolicitudClienteController). */
@Service()
export class SolicitudService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/clientes/solicitudes`;

  /** La más nueva primero, hasta 200. Sin tipo trae todos. */
  listar(estado: EstadoSolicitud, tipo?: TipoSolicitud) {
    let params = new HttpParams().set('estado', estado);
    if (tipo) params = params.set('tipo', tipo);
    return this.http.get<SolicitudCliente[]>(this.apiUrl, { params });
  }

  /** Reactiva la cuenta; el backend le manda el mail al cliente. 409 si ya fue resuelta. */
  aprobar(publicId: string) {
    return this.http.put<SolicitudCliente>(`${this.apiUrl}/${publicId}/aprobar`, {});
  }

  /** El motivo le llega al cliente por mail. 409 si ya fue resuelta. */
  rechazar(publicId: string, motivo: string) {
    return this.http.put<SolicitudCliente>(`${this.apiUrl}/${publicId}/rechazar`, { motivo });
  }
}
