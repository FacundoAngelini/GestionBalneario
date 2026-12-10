export const ROLES = {
  ADMIN: 'ROLE_ADMIN',
  GERENTE: 'ROLE_GERENTE',
  ADMINISTRACION: 'ROLE_ADMINISTRACION',
  CARPERO: 'ROLE_CARPERO',
  CAJERO: 'ROLE_CAJERO',
  MOZO: 'ROLE_MOZO',
  COCINERO: 'ROLE_COCINERO',
  REPARTIDOR: 'ROLE_REPARTIDOR',
  CLIENTE: 'ROLE_CLIENTE',
  RESTRINGIDO: 'ROLE_RESTRINGIDO', 
} as const;

// Personal con pantallas de gestión: ven reservas e inventario
export const ROLES_PERSONAL = [ROLES.ADMIN, ROLES.GERENTE, ROLES.ADMINISTRACION];
export const ROLES_RESUELVEN_RESERVAS = ROLES_PERSONAL;
// El carpero también ve las reservas, pero sin ninguna acción
export const ROLES_VER_RESERVAS = [...ROLES_PERSONAL, ROLES.CARPERO];
export const ROLES_GESTION_EMPLEADOS = [ROLES.ADMIN, ROLES.GERENTE];
// Solicitudes de los clientes (G.2): igual que SolicitudClienteController
export const ROLES_SOLICITUDES = [ROLES.ADMIN, ROLES.GERENTE, ROLES.ADMINISTRACION];
// Pagos (C.7): administración ve los de reservas y el cajero los de pedidos; el backend aplica ese alcance
export const ROLES_VER_PAGOS = [ROLES.ADMIN, ROLES.GERENTE, ROLES.ADMINISTRACION, ROLES.CAJERO];
// Registrar una devolución: solo ADMIN y GERENTE (PUT /pagos/a-devolver/{id}/devolucion)
export const ROLES_REGISTRAN_DEVOLUCION = [ROLES.ADMIN, ROLES.GERENTE];

// Pantallas de pedidos (F.0): quién entra a cada una. ADMIN y GERENTE, a todas, como en el backend.
// El cajero también opera mesas y reparto (por si un cliente le consulta), con las mismas acciones que el backend le da.
export const ROLES_PEDIDOS_MESAS = [ROLES.MOZO, ROLES.CAJERO, ROLES.GERENTE, ROLES.ADMIN];
export const ROLES_PEDIDOS_COCINA = [ROLES.COCINERO, ROLES.GERENTE, ROLES.ADMIN];
export const ROLES_PEDIDOS_REPARTO = [ROLES.REPARTIDOR, ROLES.CAJERO, ROLES.GERENTE, ROLES.ADMIN];
export const ROLES_PEDIDOS_CAJA = [ROLES.CAJERO, ROLES.GERENTE, ROLES.ADMIN];
export const ROLES_PEDIDOS_CLIENTE = [ROLES.CLIENTE];
// Un pedido que paga al entregar lo cancelan cajero, gerente o admin; el repartidor no (PedidoService.cancelarPedido: 403)
export const ROLES_CANCELAN_PEDIDO_REPARTO = [ROLES.CAJERO, ROLES.GERENTE, ROLES.ADMIN];
