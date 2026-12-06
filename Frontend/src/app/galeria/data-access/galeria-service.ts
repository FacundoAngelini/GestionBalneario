import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { ImagenGaleria } from './galeria-model';

@Service()
export class GaleriaService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = `${environment.apiUrl}/galeria`;

  /** La portada primero y después por orden de subida. */
  listar() {
    return this.http.get<ImagenGaleria[]>(this.apiUrl);
  }

  // multipart/form-data: el navegador arma el Content-Type con el boundary
  subir(archivo: File, descripcion: string) {
    const datos = new FormData();
    datos.append('imagen', archivo);
    if (descripcion) datos.append('descripcion', descripcion);
    return this.http.post<ImagenGaleria>(this.apiUrl, datos);
  }

  quitar(publicId: string) {
    return this.http.delete<void>(`${this.apiUrl}/${publicId}`);
  }

  marcarPortada(publicId: string) {
    return this.http.patch<ImagenGaleria>(`${this.apiUrl}/${publicId}/portada`, {});
  }
}
