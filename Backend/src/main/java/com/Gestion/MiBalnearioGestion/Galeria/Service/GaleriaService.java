package com.Gestion.MiBalnearioGestion.Galeria.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Galeria.DTO.ImagenGaleriaDTO;
import com.Gestion.MiBalnearioGestion.Galeria.Entity.ImagenGaleriaEntity;
import com.Gestion.MiBalnearioGestion.Galeria.Mapper.ImagenGaleriaMapper;
import com.Gestion.MiBalnearioGestion.Galeria.Repository.ImagenGaleriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Galería pública del balneario.
 *
 * Reglas de portada: la primera imagen queda como portada; marcar otra desmarca la anterior;
 * al quitar la portada, la hereda la imagen más antigua que quede. Si hay imágenes, hay una portada.
 */
@Service
@RequiredArgsConstructor
public class GaleriaService implements IGaleriaService {

    /** Tope de imágenes: cuida la cuota de Cloudinary y el peso de la página pública. */
    static final int MAXIMO_IMAGENES = 20;

    static final int MAXIMO_DESCRIPCION = 150;

    /** Subcarpeta de Cloudinary para la galería. */
    static final String CARPETA = "galeria";

    private static final String ENTIDAD = "ImagenGaleriaEntity";

    private final ImagenGaleriaRepository repositorio;

    private final ImagenGaleriaMapper mapper;

    private final IImagenService imagenService;

    private final LimpiezaImagenes limpieza;

    @Transactional(readOnly = true)
    @Override
    public List<ImagenGaleriaDTO> listar() {
        return repositorio.findAllByOrderByPortadaDescFechaSubidaAscIdAsc().stream()
                .map(mapper::convertToDTO)
                .toList();
    }

    @Transactional
    @Override
    public ImagenGaleriaDTO subir(MultipartFile archivo, String descripcion) {
        // Todo lo que se puede rechazar se controla antes de subir, para no gastar cuota de Cloudinary
        String descripcionLimpia = normalizarDescripcion(descripcion);
        long cantidad = repositorio.count();
        if (cantidad >= MAXIMO_IMAGENES) {
            throw new DatosInvalidoException("La galería admite hasta " + MAXIMO_IMAGENES + " imágenes", ENTIDAD);
        }

        ImagenSubida subida = imagenService.subir(archivo, CARPETA);
        limpieza.borrarSiSeRevierte(subida.idCloudinary());

        ImagenGaleriaEntity imagen = ImagenGaleriaEntity.builder()
                .url(subida.url())
                .idCloudinary(subida.idCloudinary())
                .descripcion(descripcionLimpia)
                .portada(cantidad == 0)
                .fechaSubida(LocalDateTime.now())
                .build();
        return mapper.convertToDTO(repositorio.save(imagen));
    }

    @Transactional
    @Override
    public void quitar(UUID publicId) {
        ImagenGaleriaEntity imagen = buscar(publicId);

        if (Boolean.TRUE.equals(imagen.getPortada())) {
            // Se busca antes de borrar para no depender del flush de la eliminación
            repositorio.findFirstByPublicIdNotOrderByFechaSubidaAscIdAsc(publicId).ifPresent(siguiente -> {
                siguiente.setPortada(true);
                repositorio.save(siguiente);
            });
        }
        repositorio.delete(imagen);

        limpieza.borrarDespuesDelCommit(imagen.getIdCloudinary());
    }

    @Transactional
    @Override
    public ImagenGaleriaDTO marcarPortada(UUID publicId) {
        ImagenGaleriaEntity imagen = buscar(publicId);
        if (Boolean.TRUE.equals(imagen.getPortada())) {
            return mapper.convertToDTO(imagen);
        }

        for (ImagenGaleriaEntity anterior : repositorio.findByPortadaTrue()) {
            anterior.setPortada(false);
            repositorio.save(anterior);
        }
        imagen.setPortada(true);
        return mapper.convertToDTO(repositorio.save(imagen));
    }

    private ImagenGaleriaEntity buscar(UUID publicId) {
        return repositorio.findByPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No se encontró la imagen con id " + publicId, ENTIDAD));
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
