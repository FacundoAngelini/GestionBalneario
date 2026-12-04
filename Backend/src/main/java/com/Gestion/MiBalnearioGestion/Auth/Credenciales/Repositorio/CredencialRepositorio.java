package com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface CredencialRepositorio extends JpaRepository<CredencialEntity, Long> {
    Optional<CredencialEntity> findByNombreUsuario(String nombreUsuario);
    boolean existsByNombreUsuario(String nombreUsuario);
    Optional<CredencialEntity> findByUsuario(UsuarioEntity usuario);

    /** Solo la marca de corte de sesiones: lo consulta el filtro JWT en cada request, sin cargar roles ni permisos. */
    @Query("select c.sesionesValidasDesde from CredencialEntity c where c.nombreUsuario = :nombreUsuario")
    Optional<Instant> findSesionesValidasDesdeByNombreUsuario(@Param("nombreUsuario") String nombreUsuario);
}
