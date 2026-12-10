import { computed, inject, Service, Signal } from '@angular/core';
import { AuthClient } from '../../auth/data-access/auth-client';
import { ROUTE_SEGMENTS } from '../../core/constants/route-segments.constants';
import { PendientesReservas } from '../../reservas/data-access/pendientes-reservas';
import {
  ROLES,
  ROLES_GESTION_EMPLEADOS,
  ROLES_PEDIDOS_CAJA,
  ROLES_PEDIDOS_CLIENTE,
  ROLES_PEDIDOS_COCINA,
  ROLES_PEDIDOS_MESAS,
  ROLES_PEDIDOS_REPARTO,
  ROLES_PERSONAL,
  ROLES_SOLICITUDES,
  ROLES_VER_PAGOS,
  ROLES_VER_RESERVAS,
} from '../../auth/data-access/roles.constants';

export interface ItemMenu {
  etiqueta: string;
  icono: string;
  ruta: string;
  roles: readonly string[];
  insignia?: Signal<number>;
}

@Service()
export class MenuLateral {
  private readonly auth = inject(AuthClient);
  private readonly pendientes = inject(PendientesReservas);

  private readonly todos: readonly ItemMenu[] = [
    {
      etiqueta: 'Mis reservas',
      icono: 'event_available',
      ruta: '/reservas/mis-reservas',
      roles: [ROLES.CLIENTE],
    },
    {
      etiqueta: 'Mis pedidos',
      icono: 'restaurant_menu',
      ruta: `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.misPedidos}`,
      roles: ROLES_PEDIDOS_CLIENTE,
    },
    {
      etiqueta: 'Gestión de reservas',
      icono: 'event_note',
      ruta: `/${ROUTE_SEGMENTS.reservas}/${ROUTE_SEGMENTS.gestionReservas}`,
      roles: ROLES_VER_RESERVAS, // el carpero la ve sin acciones
      insignia: this.pendientes.cantidad,
    },
    {
      etiqueta: 'Mesas',
      icono: 'table_restaurant',
      ruta: `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.mesas}`,
      roles: ROLES_PEDIDOS_MESAS,
    },
    {
      etiqueta: 'Cocina',
      icono: 'soup_kitchen',
      ruta: `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.cocina}`,
      roles: ROLES_PEDIDOS_COCINA,
    },
    {
      etiqueta: 'Reparto',
      icono: 'delivery_dining',
      ruta: `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.reparto}`,
      roles: ROLES_PEDIDOS_REPARTO,
    },
    {
      etiqueta: 'Caja de pedidos',
      icono: 'point_of_sale',
      ruta: `/${ROUTE_SEGMENTS.pedidos}/${ROUTE_SEGMENTS.caja}`,
      roles: ROLES_PEDIDOS_CAJA,
    },
    {
      etiqueta: 'Inventario',
      icono: 'inventory_2',
      ruta: `/${ROUTE_SEGMENTS.recursos}`,
      roles: ROLES_PERSONAL,
    },
    {
      etiqueta: 'Clientes',
      icono: 'groups',
      ruta: `/${ROUTE_SEGMENTS.clientes}`,
      roles: ROLES_PERSONAL,
    },
    {
      etiqueta: 'Solicitudes',
      icono: 'how_to_reg',
      ruta: `/${ROUTE_SEGMENTS.solicitudes}`,
      roles: ROLES_SOLICITUDES,
    },
    {
      etiqueta: 'Empleados',
      icono: 'badge',
      ruta: `/${ROUTE_SEGMENTS.empleados}`,
      roles: ROLES_GESTION_EMPLEADOS,
    },
    {
  etiqueta: 'Productos',
  icono: 'shopping_bag',
  ruta: `/${ROUTE_SEGMENTS.productos}`,
  roles: [ROLES.ADMIN, ROLES.GERENTE],
},
    {
      etiqueta: 'Galería',
      icono: 'photo_library',
      ruta: `/${ROUTE_SEGMENTS.galeria}`,
      roles: [ROLES.ADMIN, ROLES.GERENTE],
    },
    {
      etiqueta: 'Pagos',
      icono: 'payments',
      ruta: `/${ROUTE_SEGMENTS.pagos}`,
      roles: ROLES_VER_PAGOS,
    },
    {
      etiqueta: 'Pagos a devolver',
      icono: 'currency_exchange',
      ruta: `/${ROUTE_SEGMENTS.pagosADevolver}`,
      roles: [ROLES.ADMIN, ROLES.GERENTE],
    },
    {
      etiqueta: 'Configuración',
      icono: 'settings',
      ruta: `/${ROUTE_SEGMENTS.configuracion}`,
      roles: [ROLES.ADMIN], // temporada y descuento por efectivo
    },
  ];

  // Solo los ítems que el usuario logueado puede ver
  readonly items = computed(() => this.todos.filter((item) => this.auth.tieneAlgunRol(item.roles)));
  readonly hayItems = computed(() => this.items().length > 0);

}

