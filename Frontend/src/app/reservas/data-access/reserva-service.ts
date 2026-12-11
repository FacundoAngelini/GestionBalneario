import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import {
  CancelarReservaRequest,
  CheckoutResponse,
  ClienteBusqueda,
  Comprobante,
  EventoReserva,
  MetodoCobro,
  Reserva,
  ReservaPresencialRequest,
  ReservaPresencialResponse,
  ReservaRequest,
  SolicitudCancelacion,
  SolicitudCancelacionRequest,
} from './reserva-model';

@Service()
export class ReservaService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/reservas`;

  // ---- Cliente ----
  reservarSinPago(pedido: ReservaRequest) {
    return this.http.post<Reserva>(`${this.apiUrl}/sin-pago`, pedido);
  }

  /** Crea la reserva pendiente y el link de Mercado Pago (vence a los 15 minutos). */
  checkoutOnline(pedido: ReservaRequest) {
    return this.http.post<CheckoutResponse>(`${this.apiUrl}/checkout-online`, pedido);
  }

  obtener(publicId: string) {
    return this.http.get<Reserva>(`${this.apiUrl}/${publicId}`);
  }

  misReservas(clientePublicId: string) {
    const params = new HttpParams().set('clientePublicId', clientePublicId);
    return this.http.get<Reserva[]>(this.apiUrl, { params });
  }

  cancelar(pedido: CancelarReservaRequest) {
    return this.http.put<void>(`${this.apiUrl}/cancelar`, pedido);
  }

  /** Pide cancelar una reserva pagada: sigue vigente hasta que el personal la apruebe (ADR 0017). */
  solicitarCancelacion(publicId: string, pedido: SolicitudCancelacionRequest) {
    return this.http.post<SolicitudCancelacion>(`${this.apiUrl}/${publicId}/solicitud-cancelacion`, pedido);
  }

  // ---- Cliente y personal ----
  /** Cocheras que quedarían sin carpa ni sombrilla si se cancela esta reserva. */
  cocherasDependientes(reservaPublicId: string) {
    return this.http.get<Reserva[]>(`${this.apiUrl}/${reservaPublicId}/cocheras-dependientes`);
  }

  comprobante(publicId: string) {
    return this.http.get<Comprobante>(`${this.apiUrl}/${publicId}/cobro`);
  }

  // ---- Personal ----
  todas() {
    return this.http.get<Reserva[]>(this.apiUrl);
  }

  pendientes() {
    const params = new HttpParams().set('estado', 'PENDIENTE');
    return this.http.get<Reserva[]>(this.apiUrl, { params });
  }

  confirmar(publicId: string) {
    return this.http.put<Reserva>(`${this.apiUrl}/${publicId}/confirmar`, {});
  }

  rechazar(publicId: string) {
    return this.http.put<Reserva>(`${this.apiUrl}/${publicId}/rechazar`, {});
  }

  cancelarAdministrativa(publicId: string, cancelarCocheras: boolean) {
    const params = new HttpParams().set('cancelarCocherasAsociadas', cancelarCocheras);
    return this.http.put<void>(`${this.apiUrl}/${publicId}/cancelar-administrativo`, {}, { params });
  }

  registrarCobro(publicId: string, metodoPago: MetodoCobro) {
    return this.http.post<Comprobante>(`${this.apiUrl}/${publicId}/cobro`, { metodoPago });
  }

  /** Con devolverDinero, el cobro queda en "Pagos a devolver" (C.6d). */
  anularCobro(publicId: string, motivo: string, devolverDinero = false) {
    return this.http.put<Reserva>(`${this.apiUrl}/${publicId}/cobro/anular`, { motivo, devolverDinero });
  }

  /** Da por resuelto el aviso "Requiere revisión" (solo admin, gerente y administración). */
  resolverRevision(publicId: string, motivo: string) {
    return this.http.put<Reserva>(`${this.apiUrl}/${publicId}/revision/resolver`, { motivo });
  }

  historial(publicId: string) {
    return this.http.get<EventoReserva[]>(`${this.apiUrl}/${publicId}/historial`);
  }

  // ---- Mostrador ----
  crearPresencial(pedido: ReservaPresencialRequest) {
    return this.http.post<ReservaPresencialResponse>(`${this.apiUrl}/presencial`, pedido);
  }

  buscarClientePorDni(dni: number) {
    const params = new HttpParams().set('dni', dni);
    return this.http.get<ClienteBusqueda>(`${environment.apiUrl}/clientes/buscar`, { params });
  }

  configuracionPago() {
    return this.http.get<{ descuentoEfectivo: number }>(`${environment.apiUrl}/configuracion/pagos`);
  }
}