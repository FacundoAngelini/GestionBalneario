export const ROUTE_SEGMENTS = {
  auth: 'auth',
  login: 'login',
  registro: 'registro',
  // destino del link del mail de recuperación (EmailService.RUTA_RESTABLECER_CONTRASENIA)
  restablecerContrasenia: 'restablecer-contrasenia',
  olvideContrasenia: 'olvide-contrasenia',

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
  //galería del balneario
  galeria: 'galeria',


  unauthorized: 'no-autorizado'
} as const;

export const MIN_PORCENTAJE = -90;
export const MAX_PORCENTAJE = 300;