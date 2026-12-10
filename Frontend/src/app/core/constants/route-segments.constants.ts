export const ROUTE_SEGMENTS = {
  auth: 'auth',
  login: 'login',
  registro: 'registro',
  // destino del link del mail de recuperación (EmailService.RUTA_RESTABLECER_CONTRASENIA)
  restablecerContrasenia: 'restablecer-contrasenia',
  olvideContrasenia: 'olvide-contrasenia',
  olvideUsuario: 'olvide-usuario',

  panel: 'panel',
  perfil: 'perfil',

  catalogo: 'catalogo',
  productos: 'productos',
  cargarProducto: 'cargar',
  reservas: 'reservas',
  /* nuevaReserva: 'nueva', */
  misReservas: 'mis-reservas',
  sinPago: 'sin-pago',
  gestionReservas: 'gestion',
  recursos: 'recursos',
  cargaMasiva: 'carga-masiva',
  precios: 'precios',
  presencial: 'presencial',
  confirmar: 'confirmar',
  comprobante: 'comprobante',

  //empleados
  empleados: 'empleados',
  nuevo: 'nuevo',
  editar: 'editar',
  //clientes
  clientes: 'clientes',
  //solicitudes de los clientes (ADMIN, GERENTE y ADMINISTRACION)
  solicitudes: 'solicitudes',
  //galería del balneario
  galeria: 'galeria',
  //pagos (ADMIN, GERENTE, ADMINISTRACION y CAJERO)
  pagos: 'pagos',
  //pagos a devolver (ADMIN y GERENTE)
  pagosADevolver: 'pagos-a-devolver',
  //configuración: temporada y descuento por efectivo (solo ADMIN)
  configuracion: 'configuracion',
  //vuelta de Mercado Pago (fijas en mp.backurl de application.yaml)
  pagoExitoso: 'pago-exitoso',
  pagoFallido: 'pago-fallido',
  pagoPendiente: 'pago-pendiente',
  //pedidos (F.0): una pantalla por rol bajo /pedidos
  pedidos: 'pedidos',
  mesas: 'mesas',
  cocina: 'cocina',
  reparto: 'reparto',
  caja: 'caja',
  misPedidos: 'mis-pedidos',


  unauthorized: 'no-autorizado'
} as const;

export const MIN_PORCENTAJE = -90;
export const MAX_PORCENTAJE = 300;
