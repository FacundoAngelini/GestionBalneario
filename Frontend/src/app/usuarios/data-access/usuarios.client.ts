import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import {
  ActualizarPerfilRequest,
  CambioContraseniaRequest,
  CambioNombreUsuarioRequest,
  PerfilCliente,
  PerfilEmpleado,
  PerfilUsuario,
  SolicitudCambioDni,
} from './usuario-model';

@Service()
export class UsuarioClient {
  private readonly http = inject(HttpClient);
  private readonly usuariosUrl = `${environment.apiUrl}/usuarios`;
  private readonly clientesUrl = `${environment.apiUrl}/clientes`;
  private readonly empleadosUrl = `${environment.apiUrl}/empleados`;

  obtenerMiPerfil() {
    return this.http.get<PerfilUsuario>(`${this.usuariosUrl}/me`);
  }

  actualizarMiPerfil(datos: ActualizarPerfilRequest) {
    return this.http.patch<PerfilCliente>(`${this.clientesUrl}/me`, datos);
  }

  actualizarMiFichaEmpleado(datos: { email: string; telefono: string }) {
    return this.http.patch<PerfilEmpleado>(`${this.empleadosUrl}/me`, datos);
  }

  cambiarContrasenia(datos: CambioContraseniaRequest) {
    return this.http.patch<void>(`${this.usuariosUrl}/me/contrasenia`, datos);
  }

  cambiarNombreUsuario(datos: CambioNombreUsuarioRequest) {
    return this.http.patch<void>(`${this.usuariosUrl}/me/nombre-usuario`, datos);
  }

  darmeDeBaja(datos: { motivo: string }) {
    return this.http.post<void>(`${this.clientesUrl}/me/baja`, datos);
  }

  /**
   * Pide el cambio de DNI (G.3): número, comentario y las fotos del frente y del dorso en un solo FormData.
   * Sin fijar Content-Type: el navegador arma el multipart; el JWT lo pone el interceptor.
   */
  solicitarCambioDni(datos: { dni: number; comentario: string; frente: File; dorso: File }) {
    const cuerpo = new FormData();
    cuerpo.append('dni', String(datos.dni));
    if (datos.comentario.trim()) cuerpo.append('comentario', datos.comentario.trim());
    cuerpo.append('frente', datos.frente);
    cuerpo.append('dorso', datos.dorso);
    return this.http.post<SolicitudCambioDni>(`${this.clientesUrl}/me/solicitudes/cambio-dni`, cuerpo);
  }

  /** La última solicitud de cambio de DNI del cliente; null (204) si nunca pidió una. */
  miSolicitudCambioDni() {
    return this.http.get<SolicitudCambioDni | null>(`${this.clientesUrl}/me/solicitudes/cambio-dni`);
  }
}