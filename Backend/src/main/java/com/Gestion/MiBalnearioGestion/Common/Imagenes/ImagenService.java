package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Sube y borra imágenes en Cloudinary.
 *
 * El formato se decide por los primeros bytes del archivo (su firma), no por la extensión
 * ni por el content-type que manda el cliente: los dos se pueden falsificar ({@link ValidadorImagen}).
 * Si el archivo no pasa la validación, no se llama a Cloudinary.
 */
@Slf4j
@Service
public class ImagenService implements IImagenService {

    static final long TAMANIO_MAXIMO = ValidadorImagen.TAMANIO_MAXIMO;
    private static final String ENTIDAD = "Imagen";
    private static final Pattern SUBCARPETA_VALIDA = Pattern.compile("[a-z0-9-]{1,50}");

    private final Cloudinary cloudinary;
    private final String carpeta;

    public ImagenService(Cloudinary cloudinary, @Value("${cloudinary.carpeta}") String carpeta) {
        this.cloudinary = cloudinary;
        this.carpeta = carpeta;
    }

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ImagenSubida subir(MultipartFile archivo, String subcarpeta) {
        if (subcarpeta == null || !SUBCARPETA_VALIDA.matcher(subcarpeta).matches()) {
            throw new IllegalArgumentException("Subcarpeta de imágenes inválida: " + subcarpeta);
        }
        byte[] contenido = leerYValidar(archivo);

        Map<?, ?> resultado;
        try {
            resultado = cloudinary.uploader().upload(contenido, ObjectUtils.asMap(
                    "folder", carpeta + "/" + subcarpeta,
                    "resource_type", "image",
                    "allowed_formats", "jpg,png,webp",
                    "use_filename", false,
                    "unique_filename", true,
                    "overwrite", false));
        } catch (IOException | RuntimeException e) {
            throw new ImagenExternaException("Cloudinary no pudo subir la imagen", e);
        }

        Object url = resultado == null ? null : resultado.get("secure_url");
        Object id = resultado == null ? null : resultado.get("public_id");
        if (url == null || id == null) {
            throw new ImagenExternaException("Cloudinary respondió sin secure_url o public_id");
        }
        return new ImagenSubida(url.toString(), id.toString());
    }

    @Override
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public void borrar(String idCloudinary) {
        if (idCloudinary == null || idCloudinary.isBlank()) {
            throw new DatosInvalidoException("falta el identificador de la imagen", ENTIDAD);
        }
        Map<?, ?> resultado;
        try {
            resultado = cloudinary.uploader().destroy(idCloudinary, ObjectUtils.asMap(
                    "resource_type", "image",
                    "invalidate", true));
        } catch (IOException | RuntimeException e) {
            throw new ImagenExternaException("Cloudinary no pudo borrar la imagen " + idCloudinary, e);
        }

        Object estado = resultado == null ? null : resultado.get("result");
        if ("not found".equals(estado)) {
            log.warn("Se pidió borrar la imagen {} pero Cloudinary no la tiene", idCloudinary);
        } else if (!"ok".equals(estado)) {
            throw new ImagenExternaException("Cloudinary respondió '" + estado + "' al borrar " + idCloudinary);
        }
    }

    private byte[] leerYValidar(MultipartFile archivo) {
        return ValidadorImagen.leerYValidar(archivo, ENTIDAD).contenido();
    }
}
