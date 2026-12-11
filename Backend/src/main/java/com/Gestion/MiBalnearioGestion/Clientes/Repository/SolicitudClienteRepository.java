package com.Gestion.MiBalnearioGestion.Clientes.Repository;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.SolicitudClienteEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SolicitudClienteRepository extends JpaRepository<SolicitudClienteEntity, Long> {

    /** Bloqueada para que dos personas no resuelvan la misma solicitud a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SolicitudClienteEntity s WHERE s.publicId = :publicId")
    Optional<SolicitudClienteEntity> bloquearPorPublicId(@Param("publicId") UUID publicId);

    Optional<SolicitudClienteEntity> findFirstByCliente_IdAndTipoAndEstado(
            Long clienteId, ETipoSolicitud tipo, EEstadoSolicitud estado);

    long countByCliente_IdAndTipoAndEstadoAndFechaResolucionAfter(
            Long clienteId, ETipoSolicitud tipo, EEstadoSolicitud estado, LocalDateTime desde);

    /** La más nueva de un tipo, para que el cliente vea cómo quedó su última solicitud. */
    Optional<SolicitudClienteEntity> findFirstByCliente_IdAndTipoOrderByFechaSolicitudDescIdDesc(
            Long clienteId, ETipoSolicitud tipo);

    Optional<SolicitudClienteEntity> findByPublicId(UUID publicId);

    /** Solicitudes de cancelación de esas reservas, de la más vieja a la más nueva. */
    List<SolicitudClienteEntity> findByReserva_IdInOrderByIdAsc(Collection<Long> reservaIds);

    @Query("""
            SELECT s FROM SolicitudClienteEntity s JOIN FETCH s.cliente
            WHERE (:estado IS NULL OR s.estado = :estado) AND (:tipo IS NULL OR s.tipo = :tipo)
            ORDER BY s.fechaSolicitud DESC, s.id DESC
            """)
    List<SolicitudClienteEntity> buscar(@Param("estado") EEstadoSolicitud estado,
                                        @Param("tipo") ETipoSolicitud tipo, Pageable pagina);
}
