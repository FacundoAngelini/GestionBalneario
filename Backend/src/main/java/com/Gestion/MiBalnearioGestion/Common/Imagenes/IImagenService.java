package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import org.springframework.web.multipart.MultipartFile;

public interface IImagenService {

    /**
     * Valida y sube una imagen JPG, PNG o WEBP de hasta 5 MB.
     *
     * @param subcarpeta carpeta dentro de la carpeta del proyecto (por ejemplo "productos"):
     *                   letras minúsculas, números y guiones
     */
    ImagenSubida subir(MultipartFile archivo, String subcarpeta);

    /** Borra una imagen. Si ya no existe en Cloudinary, no es un error. */
    void borrar(String idCloudinary);
}
