// Mismos límites que ImagenService en el backend: JPG, PNG o WEBP de hasta 5 MB
export const TAMANIO_MAXIMO_IMAGEN = 5 * 1024 * 1024;
export const TIPOS_IMAGEN_ACEPTADOS = 'image/jpeg,image/png,image/webp';

export const MENSAJES_IMAGEN = {
  vacia: 'No se recibió ninguna imagen.',
  grande: 'La imagen supera los 5 MB.',
  formato: 'El archivo no es una imagen JPG, PNG o WEBP.',
  lectura: 'No se pudo leer la imagen.',
} as const;
