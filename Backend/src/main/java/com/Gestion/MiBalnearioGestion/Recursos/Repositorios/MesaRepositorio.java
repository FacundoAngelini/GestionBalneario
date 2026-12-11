package com.Gestion.MiBalnearioGestion.Recursos.Repositorios;

import com.Gestion.MiBalnearioGestion.Recursos.Entity.MesaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;
@Repository
public interface MesaRepositorio extends JpaRepository<MesaEntity, Long>, JpaSpecificationExecutor<MesaEntity> {
    Optional<MesaEntity> findByPublicId(UUID publicId);
    Optional<MesaEntity> findByNumero(int numero);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MesaEntity m WHERE m.publicId = :publicId")
    Optional<MesaEntity> bloquearPorPublicId(@Param("publicId") UUID publicId);
}
