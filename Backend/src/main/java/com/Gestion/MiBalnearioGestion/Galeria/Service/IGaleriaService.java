package com.Gestion.MiBalnearioGestion.Galeria.Service;

import com.Gestion.MiBalnearioGestion.Galeria.DTO.ImagenGaleriaDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IGaleriaService {

    /** La portada primero y después por orden de subida. */
    List<ImagenGaleriaDTO> listar();

    /** Sube una imagen. La primera de la galería queda como portada. */
    ImagenGaleriaDTO subir(MultipartFile archivo, String descripcion);

    /** Quita la imagen y la borra de Cloudinary tras el commit. Si era la portada, pasa a la más antigua. */
    void quitar(UUID publicId);

    /** Marca la imagen como portada y desmarca la anterior. */
    ImagenGaleriaDTO marcarPortada(UUID publicId);
}
