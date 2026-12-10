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
 * ni por el content-type que manda el cliente: los dos se pueden falsificar.
 * Si el archivo no pasa la validación, no se llama a Cloudinary.
 */
@Slf4j
@Service
public class ImagenService implements IImagenService {

    static final long TAMANIO_MAXIMO = 5L * 1024 * 1024;
    private static final String ENTIDAD = "Imagen";
    private static final Pattern SUBCARPETA_VALIDA = Pattern.compile("[a-z0-9-]{1,50}");

    private static final byte[] FIRMA_JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] FIRMA_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] FIRMA_RIFF = {'R', 'I', 'F', 'F'};
    private static final byte[] FIRMA_WEBP = {'W', 'E', 'B', 'P'};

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
        if (archivo == null || archivo.isEmpty()) {
            throw new DatosInvalidoException("no se recibió ninguna imagen", ENTIDAD);
        }
        if (archivo.getSize() > TAMANIO_MAXIMO) {
            throw new DatosInvalidoException("la imagen supera los 5 MB", ENTIDAD);
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new DatosInvalidoException("no se pudo leer la imagen", ENTIDAD);
        }
        // getSize() viene del cliente o del servidor de aplicaciones: se vuelve a medir lo leído.
        if (contenido.length == 0) {
            throw new DatosInvalidoException("no se recibió ninguna imagen", ENTIDAD);
        }
        if (contenido.length > TAMANIO_MAXIMO) {
            throw new DatosInvalidoException("la imagen supera los 5 MB", ENTIDAD);
        }
        if (!esFormatoPermitido(contenido)) {
            throw new DatosInvalidoException("el archivo no es una imagen JPG, PNG o WEBP", ENTIDAD);
        }
        return contenido;
    }

    static boolean esFormatoPermitido(byte[] b) {
        return empiezaCon(b, 0, FIRMA_JPG)
                || empiezaCon(b, 0, FIRMA_PNG)
                || (empiezaCon(b, 0, FIRMA_RIFF) && empiezaCon(b, 8, FIRMA_WEBP));
    }

    private static boolean empiezaCon(byte[] datos, int desde, byte[] firma) {
        if (datos.length < desde + firma.length) {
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
