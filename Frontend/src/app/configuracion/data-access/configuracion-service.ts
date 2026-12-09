import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { Temporada } from '../../recursos/data-access/recurso-model';
import { ConfiguracionPago } from './configuracion-model';

/**
 * Configuración del balneario: temporada y descuento por efectivo.
 * Leer la temporada es público; leer el descuento, ADMIN, GERENTE y ADMINISTRACION. Cambiar cualquiera de los
 * dos, solo ADMIN (lo controla el backend con @PreAuthorize).
 */
@Service()
export class ConfiguracionService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  obtenerTemporada() {
    return this.http.get<Temporada>(`${this.apiUrl}/temporada`);
  }

  guardarTemporada(temporada: Temporada) {
    return this.http.put<Temporada>(`${this.apiUrl}/temporada`, temporada);
  }

  obtenerPagos() {
    return this.http.get<ConfiguracionPago>(`${this.apiUrl}/configuracion/pagos`);
  }

  guardarDescuentoEfectivo(descuentoEfectivo: number) {
    return this.http.put<ConfiguracionPago>(`${this.apiUrl}/configuracion/pagos`, { descuentoEfectivo });
  }
}
