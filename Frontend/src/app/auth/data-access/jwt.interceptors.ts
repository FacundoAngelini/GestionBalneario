import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { environment } from '../../core/environments/environment';
import { AuthClient } from './auth-client';

/**
 * Las rutas públicas del backend, con su método exacto: la misma lista que SecurityConfig, menos el
 * webhook, que solo lo llama Mercado Pago. Sin token, una sesión cortada no rompe las páginas públicas
 * (el backend responde 401 a un token inválido incluso en una ruta pública).
 */
const RUTAS_PUBLICAS = new Set([
  'POST /auth/login',
  'POST /auth/register',
  'POST /auth/refresh',
  'POST /auth/contrasenia-olvidada',
  'POST /auth/resetear-contrasenia',
  'POST /auth/usuario-olvidado',
  'POST /auth/reactivacion',
  'GET /productos/disponibles',
  'GET /recursos/catalogo',
  'GET /temporada',
  'GET /galeria',
  'GET /mapa',
]);

export const jwtInterceptor: HttpInterceptorFn = (req, next) => {
  const token = inject(AuthClient).accessToken();
  const esDeNuestraApi = req.url.startsWith(environment.apiUrl);
  const ruta = req.url.slice(environment.apiUrl.length).split('?')[0];
  const esPublica = RUTAS_PUBLICAS.has(`${req.method} ${ruta}`);

  if (!token || !esDeNuestraApi || esPublica) {
    return next(req);
  }
  return next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};