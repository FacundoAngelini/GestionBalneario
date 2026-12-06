package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/**
 * Cloudinary no pudo subir o borrar una imagen. La traduce el handler a 502.
 * El mensaje es para el log; el usuario ve un texto genérico.
 */
public class ImagenExternaException extends RuntimeException {

    public ImagenExternaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public ImagenExternaException(String mensaje) {
        super(mensaje);
    }
}
