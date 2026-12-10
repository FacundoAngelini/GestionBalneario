export interface LoginRequest {
  nombreUsuario: string;
  contrasenia: string;
}

/** Código del 403 del login cuando un cliente dado de baja ingresa con la contraseña correcta (G.2). */
export const CODIGO_CUENTA_DADA_DE_BAJA = 'CUENTA_DADA_DE_BAJA';
/** Igual que SolicitudReactivacionDTO.comentario (@Size(max = 300)). */
export const MAX_COMENTARIO_REACTIVACION = 300;

/** POST /auth/reactivacion: exige las credenciales de la cuenta dada de baja. */
export interface SolicitudReactivacionRequest extends LoginRequest {
  comentario: string | null;
}

export interface RegistroClienteRequest {
  nombreUsuario: string;
  contrasenia: string;
  nombre: string;
  apellido: string;
  email: string;
  telefono: string;
  dni: number;
}

export interface AuthResponse {
  token: string;
  refeshToken: string; // nombre del campo devuelto por el backend en openapi
}

// Nombre legible de cada rol del backend (enum Roles)
export const ETIQUETA_ROL: Record<string, string> = {
  ROLE_ADMIN: 'Administrador',
  ROLE_GERENTE: 'Gerente',
  ROLE_ADMINISTRACION: 'Administración',
  ROLE_CAJERO: 'Cajero',
  ROLE_MOZO: 'Mozo',
  ROLE_REPARTIDOR: 'Repartidor',
  ROLE_EMPLEADO: 'Empleado',
  ROLE_CLIENTE: 'Cliente',
  ROLE_CARPERO: 'Carpero',
  ROLE_COCINERO: 'Cocinero',
  ROLE_RESTRINGIDO: 'Acceso restringido',
};