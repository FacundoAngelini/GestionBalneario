import { HttpErrorResponse } from '@angular/common/http';

//Muestra mensajes no tecnicos.
const TECNICO = /could not|sql|constraint|exception|hibernate|jdbc|truncated|restringido|duplicate/i;

export function mensajeAmigable(e: HttpErrorResponse, porDefecto: string): string {
  if (e.status === 0) return 'No se pudo conectar con el servidor';
  const mensaje = String(e.error?.message ?? '');
  return mensaje && !TECNICO.test(mensaje) ? mensaje : porDefecto;
}

/** Volver a pedir lo mismo no cambia nada si no existe (404) o no hay permiso (403). */
export const sePuedeReintentar = (e: HttpErrorResponse): boolean => e.status !== 403 && e.status !== 404;