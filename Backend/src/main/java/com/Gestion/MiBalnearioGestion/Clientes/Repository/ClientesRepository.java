package com.Gestion.MiBalnearioGestion.Clientes.Repository;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientesRepository extends JpaRepository<ClienteEntity,Long>, JpaSpecificationExecutor<ClienteEntity> {

    Optional<ClienteEntity> findByPublicId(UUID IdPublico);

    Optional<ClienteEntity> findByDni(Integer dni);

    Optional<ClienteEntity> findByEmail(String email);

    Optional<ClienteEntity> findByTelefono(String telefono);

    Optional<ClienteEntity> findByUsuario_Credencial_NombreUsuario(String nombreUsuario);

    /** Bloquea la fila del cliente: así un cliente no puede tener dos solicitudes pendientes del mismo tipo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ClienteEntity c WHERE c.id = :id")
    Optional<ClienteEntity> bloquearPorId(@Param("id") Long id);
}

