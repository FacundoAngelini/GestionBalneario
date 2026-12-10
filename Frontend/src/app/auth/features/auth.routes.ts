import { Routes } from '@angular/router';
import { AuthLayout } from '../UI/auth-layout';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';

export const authRoutes: Routes = [
  {
    path: '',
    component: AuthLayout,
    children: [
      { path: '', redirectTo: 'login', pathMatch: 'full' },
      {
        path: 'login',
        loadComponent: () => import('../features/auth-login').then(m => m.Login)
      },
      {
        path: 'registro',
        loadComponent: () => import('../features/auth-registro').then(m => m.Registro)
      },
      {
        path: ROUTE_SEGMENTS.olvideContrasenia,
        loadComponent: () => import('../features/auth-olvide-contrasenia').then(m => m.OlvideContrasenia)
      },
      {
        path: ROUTE_SEGMENTS.olvideUsuario,
        loadComponent: () => import('../features/auth-olvide-usuario').then(m => m.OlvideUsuario)
      },
      {
        path: ROUTE_SEGMENTS.restablecerContrasenia,
        loadComponent: () => import('../features/auth-restablecer').then(m => m.Restablecer)
      }

    ]
  }
];

export default authRoutes;