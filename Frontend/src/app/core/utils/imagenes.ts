import { MENSAJES_IMAGEN, TAMANIO_MAXIMO_IMAGEN } from '../constants/imagenes.constants';

const FIRMA_JPG = [0xff, 0xd8, 0xff];
const FIRMA_PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
const FIRMA_RIFF = [0x52, 0x49, 0x46, 0x46]; // "RIFF"
const FIRMA_WEBP = [0x57, 0x45, 0x42, 0x50]; // "WEBP"

const empiezaCon = (datos: Uint8Array, desde: number, firma: number[]): boolean =>
  datos.length >= desde + firma.length && firma.every((byte, i) => datos[desde + i] === byte);

/** Igual que ImagenService.esFormatoPermitido: decide por los primeros bytes, no por la extensión. */
export function esFormatoPermitido(datos: Uint8Array): boolean {
  return (
    empiezaCon(datos, 0, FIRMA_JPG) ||
    empiezaCon(datos, 0, FIRMA_PNG) ||
    (empiezaCon(datos, 0, FIRMA_RIFF) && empiezaCon(datos, 8, FIRMA_WEBP))
  );
}

function leerInicio(archivo: Blob, cantidad: number): Promise<Uint8Array> {
  return new Promise((resolve, reject) => {
    const lector = new FileReader();
    lector.onload = () => resolve(new Uint8Array(lector.result as ArrayBuffer));
    lector.onerror = () => reject(lector.error);
    lector.readAsArrayBuffer(archivo.slice(0, cantidad));
  });
}

/** Valida la imagen con las mismas reglas que el backend. Devuelve el mensaje de error o null si es válida. */
export async function validarImagen(archivo: File): Promise<string | null> {
  if (archivo.size === 0) return MENSAJES_IMAGEN.vacia;
  if (archivo.size > TAMANIO_MAXIMO_IMAGEN) return MENSAJES_IMAGEN.grande;
  try {
    return esFormatoPermitido(await leerInicio(archivo, 12)) ? null : MENSAJES_IMAGEN.formato;
  } catch {
    return MENSAJES_IMAGEN.lectura;
  }
}
