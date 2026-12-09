export const ROLES = {
  ADMIN: 'ROLE_ADMIN',
  GERENTE: 'ROLE_GERENTE',
  ADMINISTRACION: 'ROLE_ADMINISTRACION',
  CARPERO: 'ROLE_CARPERO',
  CAJERO: 'ROLE_CAJERO',
  CLIENTE: 'ROLE_CLIENTE',
  RESTRINGIDO: 'ROLE_RESTRINGIDO', 
} as const;

// Personal con pantallas de gestión: ven reservas e inventario
export const ROLES_PERSONAL = [ROLES.ADMIN, ROLES.GERENTE, ROLES.ADMINISTRACION];
export const ROLES_RESUELVEN_RESERVAS = ROLES_PERSONAL;
// El carpero también ve las reservas, pero sin ninguna acción
export const ROLES_VER_RESERVAS = [...ROLES_PERSONAL, ROLES.CARPERO];
export const ROLES_GESTION_EMPLEADOS = [ROLES.ADMIN, ROLES.GERENTE];
// Pagos (C.7): administración ve los de reservas y el cajero los de pedidos; el backend aplica ese alcance
export const ROLES_VER_PAGOS = [ROLES.ADMIN, ROLES.GERENTE, ROLES.ADMINISTRACION, ROLES.CAJERO];
// Registrar una devolución: solo ADMIN y GERENTE (PUT /pagos/a-devolver/{id}/devolucion)
export const ROLES_REGISTRAN_DEVOLUCION = [ROLES.ADMIN, ROLES.GERENTE];
