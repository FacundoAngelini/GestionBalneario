package com.Gestion.MiBalnearioGestion.Clientes.Repository;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ELadoDni;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.FotoDniSolicitudEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface FotoDniSolicitudRepository extends JpaRepository<FotoDniSolicitudEntity, Long> {

    Optional<FotoDniSolicitudEntity> findBySolicitud_PublicIdAndLado(UUID solicitudPublicId, ELadoDni lado);

    /** Borra las fotos de una solicitud sin leer sus bytes. Se llama al resolverla, en la misma transacción. */
    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("DELETE FROM FotoDniSolicitudEntity f WHERE f.solicitud.id = :solicitudId")
    int borrarDeLaSolicitud(@Param("solicitudId") Long solicitudId);
}
