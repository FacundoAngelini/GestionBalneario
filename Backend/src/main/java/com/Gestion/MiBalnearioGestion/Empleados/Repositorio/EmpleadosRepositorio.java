package com.Gestion.MiBalnearioGestion.Empleados.Repositorio;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EmpleadosRepositorio extends JpaRepository<EmpleadoEntity,Long>, JpaSpecificationExecutor<EmpleadoEntity> {

    Optional<EmpleadoEntity> findByPublicId(UUID IdPublico);
    Optional<EmpleadoEntity> findByDni(int dni);
    Optional<EmpleadoEntity> findByEmail(String email);
    Optional<EmpleadoEntity> findByCuit(String cuit);
    // Empleado logueado, a partir del nombre de usuario del token
    Optional<EmpleadoEntity> findByUsuario_Credencial_NombreUsuario(String nombreUsuario);
    // Destinatarios de los avisos al personal (por ejemplo, gerentes activos para un pago a devolver)
    List<EmpleadoEntity> findByRol_TipoRolAndEstadoEmpleado(EtipoRol tipoRol, EEstadoEmpleado estadoEmpleado);

}