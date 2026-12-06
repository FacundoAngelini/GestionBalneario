export interface ImagenGaleria {
  publicId: string;
  url: string;
  descripcion: string | null;
  portada: boolean;
  fechaSubida: string;
}

// Mismos límites que GaleriaService en el backend
export const MAX_IMAGENES_GALERIA = 20;
export const MAX_DESCRIPCION_GALERIA = 150;
