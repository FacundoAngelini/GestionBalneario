package com.Gestion.MiBalnearioGestion.Common.Imagenes;

/**
 * Resultado de subir una imagen.
 *
 * @param url          URL https para mostrar la imagen
 * @param idCloudinary identificador de la imagen en Cloudinary (su "public_id"); hace falta para borrarla.
 *                     No confundir con el publicId (UUID) de las entidades del proyecto.
 */
public record ImagenSubida(String url, String idCloudinary) {
}
