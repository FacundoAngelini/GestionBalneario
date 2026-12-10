/** El mapa del balneario tal como lo devuelve `GET /mapa`. */
export interface MapaBalneario {
  url: string;
  descripcion: string | null;
  fechaSubida: string;
}

// Mismo límite que MapaService en el backend
export const MAX_DESCRIPCION_MAPA = 150;
