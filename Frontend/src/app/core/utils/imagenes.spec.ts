import { MENSAJES_IMAGEN, TAMANIO_MAXIMO_IMAGEN } from '../constants/imagenes.constants';
import { esFormatoPermitido, validarImagen } from './imagenes';

const JPG = [0xff, 0xd8, 0xff, 0xe0];
const PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
// "RIFF" + 4 bytes de largo + "WEBP"
const WEBP = [0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 0x57, 0x45, 0x42, 0x50];

const archivo = (bytes: number[], nombre = 'foto.jpg', tipo = 'image/jpeg') =>
  new File([new Uint8Array(bytes)], nombre, { type: tipo });

describe('esFormatoPermitido', () => {
  it('acepta las firmas de JPG, PNG y WEBP', () => {
    expect(esFormatoPermitido(new Uint8Array(JPG))).toBe(true);
    expect(esFormatoPermitido(new Uint8Array(PNG))).toBe(true);
    expect(esFormatoPermitido(new Uint8Array(WEBP))).toBe(true);
  });

  it('rechaza otros formatos y archivos cortos', () => {
    expect(esFormatoPermitido(new TextEncoder().encode('GIF89a'))).toBe(false);
    expect(esFormatoPermitido(new Uint8Array([0x52, 0x49, 0x46, 0x46, 0, 0, 0, 0, 0x41, 0x56, 0x49, 0x20]))).toBe(false); // RIFF AVI
    expect(esFormatoPermitido(new Uint8Array([0xff, 0xd8]))).toBe(false);
  });
});

describe('validarImagen', () => {
  it('acepta una imagen válida', async () => {
    expect(await validarImagen(archivo(PNG, 'foto.png', 'image/png'))).toBeNull();
    expect(await validarImagen(archivo(WEBP, 'foto.webp', 'image/webp'))).toBeNull();
  });

  it('rechaza un archivo vacío', async () => {
    expect(await validarImagen(archivo([]))).toBe(MENSAJES_IMAGEN.vacia);
  });

  it('rechaza una imagen de más de 5 MB', async () => {
    const grande = new Uint8Array(TAMANIO_MAXIMO_IMAGEN + 1);
    grande.set(JPG);
    expect(await validarImagen(new File([grande], 'grande.jpg', { type: 'image/jpeg' }))).toBe(MENSAJES_IMAGEN.grande);
  });

  it('acepta una imagen de exactamente 5 MB', async () => {
    const justa = new Uint8Array(TAMANIO_MAXIMO_IMAGEN);
    justa.set(JPG);
    expect(await validarImagen(new File([justa], 'justa.jpg', { type: 'image/jpeg' }))).toBeNull();
  });

  it('no confía en la extensión ni en el tipo declarado', async () => {
    const falso = new File([new TextEncoder().encode('no soy una imagen')], 'falso.jpg', { type: 'image/jpeg' });
    expect(await validarImagen(falso)).toBe(MENSAJES_IMAGEN.formato);
  });
});
