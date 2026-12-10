package com.Gestion.MiBalnearioGestion.Galeria.Repository;

import com.Gestion.MiBalnearioGestion.Galeria.Entity.ImagenGaleriaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ImagenGaleriaRepository extends JpaRepository<ImagenGaleriaEntity, Long> {

    Optional<ImagenGaleriaEntity> findByPublicId(UUID publicId);

    // Listado público: la portada primero y después por orden de subida
    List<ImagenGaleriaEntity> findAllByOrderByPortadaDescFechaSubidaAscIdAsc();

    // Lista y no Optional: si alguna vez quedaran dos marcadas, se desmarcan todas
    List<ImagenGaleriaEntity> findByPortadaTrue();

    // La más antigua de las demás: hereda la portada cuando se quita la actual
    Optional<ImagenGaleriaEntity> findFirstByPublicIdNotOrderByFechaSubidaAscIdAsc(UUID publicId);
}
