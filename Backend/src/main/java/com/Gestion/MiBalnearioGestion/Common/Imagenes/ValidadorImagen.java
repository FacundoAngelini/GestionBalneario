package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Lee y valida una imagen recibida: hasta 5 MB y JPG, PNG o WEBP según sus primeros bytes (su firma),
 * no según la extensión ni el content-type que manda el cliente, porque los dos se pueden falsificar.
 *
 * No tiene @PreAuthorize: lo usan {@link ImagenService} (fotos públicas, solo ADMIN y GERENTE) y las fotos
 * del DNI de una solicitud de cambio (las sube el cliente y se guardan en la base, G.3).
 */
public final class ValidadorImagen {

    public static final long TAMANIO_MAXIMO = 5L * 1024 * 1024;

    private static final byte[] FIRMA_JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] FIRMA_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] FIRMA_RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] FIRMA_WEBP = {'W', 'E', 'B', 'P'};

    /**
     * Textos de los errores, para nombrar el archivo que falló.
     *
     * @param faltante      lo que no llegó ("ninguna imagen")
     * @param nombre        el archivo, para el tamaño y la lectura ("la imagen")
     * @param sujetoFormato el archivo, para el formato ("el archivo")
     */
    public record Textos(String faltante, String nombre, String sujetoFormato) {
        public static final Textos IMAGEN = new Textos("ninguna imagen", "la imagen", "el archivo");
    }

    /** Contenido leído y su tipo real (image/jpeg, image/png o image/webp). */
    public record ImagenValidada(byte[] contenido, String tipoContenido) {}

    private ValidadorImagen() {
    }

    public static ImagenValidada leerYValidar(MultipartFile archivo, String entidad) {
        return leerYValidar(archivo, entidad, Textos.IMAGEN);
    }

    public static ImagenValidada leerYValidar(MultipartFile archivo, String entidad, Textos textos) {
        if (archivo == null || archivo.isEmpty()) {
            throw new DatosInvalidoException("no se recibió " + textos.faltante(), entidad);
        }
        if (archivo.getSize() > TAMANIO_MAXIMO) {
            throw new DatosInvalidoException(textos.nombre() + " supera los 5 MB", entidad);
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new DatosInvalidoException("no se pudo leer " + textos.nombre(), entidad);
        }
        // getSize() viene del cliente o del servidor de aplicaciones: se vuelve a medir lo leído.
        if (contenido.length == 0) {
            throw new DatosInvalidoException("no se recibió " + textos.faltante(), entidad);
        }
        if (contenido.length > TAMANIO_MAXIMO) {
            throw new DatosInvalidoException(textos.nombre() + " supera los 5 MB", entidad);
        }
        String tipo = tipoContenido(contenido);
        if (tipo == null) {
            throw new DatosInvalidoException(textos.sujetoFormato() + " no es una imagen JPG, PNG o WEBP", entidad);
        }
        return new ImagenValidada(contenido, tipo);
    }

    public static boolean esFormatoPermitido(byte[] datos) {
        return tipoContenido(datos) != null;
    }

    /** Tipo real según la firma, o null si no es JPG, PNG ni WEBP. */
    public static String tipoContenido(byte[] b) {
        if (empiezaCon(b, 0, FIRMA_JPG)) return "image/jpeg";
        if (empiezaCon(b, 0, FIRMA_PNG)) return "image/png";
        if (empiezaCon(b, 0, FIRMA_RIFF) && empiezaCon(b, 8, FIRMA_WEBP)) return "image/webp";
        return null;
    }

    private static boolean empiezaCon(byte[] datos, int desde, byte[] firma) {
        if (datos == null || datos.length < desde + firma.length) {
            return false;
        }
        for (int i = 0; i < firma.length; i++) {
            if (datos[desde + i] != firma[i]) {
                return false;
            }
        }
        return true;
    }
}
