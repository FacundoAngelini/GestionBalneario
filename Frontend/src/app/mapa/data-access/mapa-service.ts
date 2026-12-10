import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { map, Observable } from 'rxjs';
import { environment } from '../../core/environments/environment';
import { MapaBalneario } from './mapa-model';

@Service()
export class MapaService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/mapa`;

  /** Público. Sin mapa cargado el backend responde 204: devuelve null. */
  obtener(): Observable<MapaBalneario | null> {
    return this.http.get<MapaBalneario | null>(this.apiUrl).pipe(map((m) => m ?? null));
  }

  /** Sube el mapa o reemplaza el actual. multipart/form-data: el navegador arma el Content-Type. */
  reemplazar(archivo: File, descripcion: string) {
    const datos = new FormData();
    datos.append('imagen', archivo);
    if (descripcion) datos.append('descripcion', descripcion);
    return this.http.put<MapaBalneario>(this.apiUrl, datos);
  }

  quitar() {
    return this.http.delete<void>(this.apiUrl);
  }
}
