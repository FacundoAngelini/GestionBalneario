package com.Gestion.MiBalnearioGestion.Mapa.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Mapa.DTO.MapaBalnearioDTO;
import com.Gestion.MiBalnearioGestion.Mapa.Entity.MapaBalnearioEntity;
import com.Gestion.MiBalnearioGestion.Mapa.Repository.MapaBalnearioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Mapa del balneario: una imagen única, separada de la galería (ADR 0014).
 * Se muestra al elegir recursos para que el cliente ubique los pasillos de las carpas.
 */
@Service
@RequiredArgsConstructor
public class MapaService implements IMapaService {

    static final int MAXIMO_DESCRIPCION = 150;

    /** Subcarpeta de Cloudinary para el mapa. */
    static final String CARPETA = "mapa";

    private static final String ENTIDAD = "MapaBalnearioEntity";

    private final MapaBalnearioRepository repositorio;

    private final IImagenService imagenService;

    private final LimpiezaImagenes limpieza;

    @Transactional(readOnly = true)
    @Override
    public Optional<MapaBalnearioDTO> obtener() {
        return repositorio.findById(MapaBalnearioEntity.ID_UNICO).map(MapaService::aDTO);
    }

    @Transactional
    @Override
    public MapaBalnearioDTO reemplazar(MultipartFile archivo, String descripcion) {
        // La descripción se valida antes de subir, para no gastar cuota de Cloudinary
        String descripcionLimpia = normalizarDescripcion(descripcion);

        ImagenSubida subida = imagenService.subir(archivo, CARPETA);
        limpieza.borrarSiSeRevierte(subida.idCloudinary());

        MapaBalnearioEntity mapa = repositorio.findById(MapaBalnearioEntity.ID_UNICO).orElse(null);
        if (mapa == null) {
            mapa = MapaBalnearioEntity.builder().id(MapaBalnearioEntity.ID_UNICO).build();
        } else {
            // La imagen anterior se borra solo si el cambio se confirma
            limpieza.borrarDespuesDelCommit(mapa.getIdCloudinary());
        }
        mapa.setUrl(subida.url());
        mapa.setIdCloudinary(subida.idCloudinary());
        mapa.setDescripcion(descripcionLimpia);
        mapa.setFechaSubida(LocalDateTime.now());
        return aDTO(repositorio.save(mapa));
    }

    @Transactional
    @Override
    public void quitar() {
        MapaBalnearioEntity mapa = repositorio.findById(MapaBalnearioEntity.ID_UNICO)
                .orElseThrow(() -> new EntidadNoEncontradaException("No hay un mapa cargado", ENTIDAD));
        repositorio.delete(mapa);
        limpieza.borrarDespuesDelCommit(mapa.getIdCloudinary());
    }

    private static MapaBalnearioDTO aDTO(MapaBalnearioEntity mapa) {
        return new MapaBalnearioDTO(mapa.getUrl(), mapa.getDescripcion(), mapa.getFechaSubida());
    }

    /** Recorta espacios; vacía cuenta como sin descripción. */
    private static String normalizarDescripcion(String descripcion) {
        if (descripcion == null || descripcion.isBlank()) {
            return null;
        }
        String recortada = descripcion.strip();
        if (recortada.length() > MAXIMO_DESCRIPCION) {
            throw new DatosInvalidoException("La descripción no puede superar los " + MAXIMO_DESCRIPCION + " caracteres", ENTIDAD);
        }
        return recortada;
    }
}
