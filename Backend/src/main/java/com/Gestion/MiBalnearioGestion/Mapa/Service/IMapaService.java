package com.Gestion.MiBalnearioGestion.Mapa.Service;

import com.Gestion.MiBalnearioGestion.Mapa.DTO.MapaBalnearioDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.Optional;

public interface IMapaService {

    /** El mapa, o vacío si todavía no se subió ninguno. */
    Optional<MapaBalnearioDTO> obtener();

    /** Sube el mapa o reemplaza el que hay. El anterior se borra de Cloudinary tras el commit. */
    MapaBalnearioDTO reemplazar(MultipartFile archivo, String descripcion);

    /** Quita el mapa y lo borra de Cloudinary tras el commit. */
    void quitar();
}
