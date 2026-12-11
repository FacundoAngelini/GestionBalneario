package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.Permisos.Permisos;
import com.Gestion.MiBalnearioGestion.Auth.Permisos.PermisosEntity;
import com.Gestion.MiBalnearioGestion.Auth.Permisos.Repositorio.PermisosRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Repositorio.RolesRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Roles;
import com.Gestion.MiBalnearioGestion.Auth.Roles.RolesEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.*;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.RolRepositorio;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.RolEntity;
import com.Gestion.MiBalnearioGestion.Sector.Repositorio.SectorRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.PrecioRecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ConfgTemporadaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ConfiguracionTemporadaEntity;
import com.Gestion.MiBalnearioGestion.Sector.Entity.SectorEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Repository.UsuarioRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.MesaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.MesaRepositorio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final PermisosRepositorio permisosRepository;
    private final RolesRepositorio rolesRepository;
    private final CredencialRepositorio credentialsRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RolRepositorio empleadoRolRepository;
    private final SectorRepositorio sectorRepository;
    private final ClientesRepository clienteRepository;
    private final RecursoRepositorio recursoRepositorio;
    private final ConfgTemporadaRepository configTemporadaRepository;
    private final EmpleadosRepositorio empleadosRepositorio;
    private final MesaRepositorio mesaRepositorio;

    @org.springframework.beans.factory.annotation.Value("${app.seed.admin-password}")
    private String seedAdminPassword;

    @org.springframework.beans.factory.annotation.Value("${app.seed.gerente-password}")
    private String seedGerentePassword;

    /** Fail-fast: sin SEED_ADMIN_PASSWORD la aplicación no arranca, para no crear admin_supremo con contraseña vacía. */
    @PostConstruct
    void validarContraseniaAdmin() {
        if (seedAdminPassword == null || seedAdminPassword.isBlank()) {
            throw new IllegalStateException("SEED_ADMIN_PASSWORD no está configurada o está vacía. "
                    + "Definí la contraseña de la cuenta admin_supremo antes de arrancar el backend.");
        }
    }

    @Override
    public void run(String... args) throws Exception {

        //permisso y roles de spring
        if (rolesRepository.count() == 0) {
            PermisosEntity verReservas = permisosRepository.save(
                    new PermisosEntity(Permisos.RESERVAS_VER));
            PermisosEntity eliminarReservas = permisosRepository.save(
                    new PermisosEntity(Permisos.RESERVAS_ELIMINAR));

            RolesEntity rolAdmin = new RolesEntity(Roles.ROLE_ADMIN);
            rolAdmin.addPermit(verReservas);
            rolAdmin.addPermit(eliminarReservas);
            rolesRepository.save(rolAdmin);

            RolesEntity rolGerente = new RolesEntity(Roles.ROLE_GERENTE);
            rolGerente.addPermit(verReservas);
            rolGerente.addPermit(eliminarReservas);
            rolesRepository.save(rolGerente);

            RolesEntity rolMozo = new RolesEntity(Roles.ROLE_MOZO);
            rolMozo.addPermit(verReservas);
            rolesRepository.save(rolMozo);

            rolesRepository.save(new RolesEntity(Roles.ROLE_CLIENTE));
            rolesRepository.save(new RolesEntity(Roles.ROLE_CAJERO));
            rolesRepository.save(new RolesEntity(Roles.ROLE_EMPLEADO));
            rolesRepository.save(new RolesEntity(Roles.ROLE_REPARTIDOR));
            rolesRepository.save(new RolesEntity(Roles.ROLE_ADMINISTRACION));
            rolesRepository.save(new RolesEntity(Roles.ROLE_COCINERO));

            log.info("Roles y permisos de seguridad cargados.");
        }

        // roles del negocio
        // Roles agregados después de la primera carga (por ejemplo, carpero y administrador)
        for (Roles r : Roles.values()) {
            if (rolesRepository.findByRole(r).isEmpty()) rolesRepository.save(new RolesEntity(r));
        }
        for (EtipoRol t : EtipoRol.values()) {
            if (empleadoRolRepository.findByTipoRol(t).isEmpty()) {
                empleadoRolRepository.save(RolEntity.builder().tipoRol(t).build());
            }
        }
        if (empleadoRolRepository.count() == 0) {
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.GERENTE).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.MOZO).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.CAJERO).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.CARPERO).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.COCINERO).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.REPARTIDOR).build());
            empleadoRolRepository.save(RolEntity.builder().tipoRol(EtipoRol.ADMINISTRATIVO).build());
            log.info("Roles de negocio cargados.");
        }

        // sectores
        SectorEntity sectorAdmin;
        SectorEntity sectorSalon;
        if (sectorRepository.count() == 0) {
            sectorAdmin = sectorRepository.save(
                    SectorEntity.builder().nombre("Administracion").build());
            sectorSalon = sectorRepository.save(
                    SectorEntity.builder().nombre("Salon").build());
            sectorRepository.save(SectorEntity.builder().nombre("Cocina").build());
            sectorRepository.save(SectorEntity.builder().nombre("Playa").build());
            log.info("Sectores cargados.");
        } else {
            sectorAdmin = sectorRepository.findByNombreIgnoreCase("Administracion")
                    .orElseGet(() -> sectorRepository.save(
                            SectorEntity.builder().nombre("Administracion").build()));
            sectorSalon = sectorRepository.findByNombreIgnoreCase("Salon")
                    .orElseGet(() -> sectorRepository.save(
                            SectorEntity.builder().nombre("Salon").build()));
        }

        // mesas del salón: de la 1 a la 50 (las que ya existan no se tocan)
        for (int n = 1; n <= 50; n++) {
            if (mesaRepositorio.findByNumero(n).isEmpty()) {
                mesaRepositorio.save(MesaEntity.builder()
                        .nombre("Mesa " + n)
                        .esReservable(false)
                        .sector(sectorSalon)
                        .numero(n)
                        .capacidad(4)
                        .build());
            }
        }

        // creacion de la cuenta de un admin supremo
        if (!credentialsRepository.existsByNombreUsuario("admin_supremo")) {
            UsuarioEntity usuarioAdmin = new UsuarioEntity();
            usuarioAdmin = usuarioRepository.save(usuarioAdmin);

            RolesEntity rolAdminDb = rolesRepository.findByRole(Roles.ROLE_ADMIN)
                    .orElseThrow(() -> new RuntimeException("El rol ADMIN no existe"));

            CredencialEntity credencialPrevia = CredencialEntity.builder()
                    .nombreUsuario("admin_supremo")
                    .roles(Set.of(rolAdminDb))
                    .build();

            CredencialEntity credencialAdmin = CredencialEntity.builder()
                    .nombreUsuario("admin_supremo")
                    .contrasenia(passwordEncoder.encode(seedAdminPassword))
                    .enabled(true)
                    .usuario(usuarioAdmin)
                    .roles(Set.of(rolAdminDb))
                    .refreshToken(jwtService.generateRefreshToken(credencialPrevia))
                    .build();

            credentialsRepository.save(credencialAdmin);
            log.info("Admin supremo creado: admin_supremo");
        }

        // Gerente de prueba, para que al probar sea más fácil: solo si se pide con SEED_GERENTE_PASSWORD.
        // En producción se deja sin definir.
        if (seedGerentePassword == null || seedGerentePassword.isBlank()) {
            log.info("SEED_GERENTE_PASSWORD sin valor: no se crea la cuenta gerente_prueba.");
        } else if (!credentialsRepository.existsByNombreUsuario("gerente_prueba")) {
            UsuarioEntity usuarioGerente = new UsuarioEntity();
            usuarioGerente = usuarioRepository.save(usuarioGerente);

            RolesEntity rolGerenteDb = rolesRepository.findByRole(Roles.ROLE_GERENTE)
                    .orElseThrow(() -> new DatosInvalidoException("El rol GERENTE no existe", "DataLoader"));

            RolEntity rolNegocioGerente = empleadoRolRepository.findByTipoRol(EtipoRol.GERENTE)
                    .orElseThrow(() -> new DatosInvalidoException("El rol de negocio GERENTE no existe", "DataLoader"));

            CredencialEntity credencialPrevia = CredencialEntity.builder()
                    .nombreUsuario("gerente_prueba")
                    .roles(Set.of(rolGerenteDb))
                    .build();

            CredencialEntity credencialGerente = CredencialEntity.builder()
                    .nombreUsuario("gerente_prueba")
                    .contrasenia(passwordEncoder.encode(seedGerentePassword))
                    .enabled(true)
                    .usuario(usuarioGerente)
                    .roles(Set.of(rolGerenteDb))
                    .refreshToken(jwtService.generateRefreshToken(credencialPrevia))
                    .build();

            credentialsRepository.save(credencialGerente);

            EmpleadoEntity gerentePrueba = EmpleadoEntity.builder()
                    .nombre("Juan")
                    .apellido("Gerente")
                    .dni(99999999)
                    .email("gerente@balneario.com")
                    .sueldo(300000)
                    .cuit("23999999999")
                    .estadoEmpleado(EEstadoEmpleado.ACTIVO)
                    .telefono("2235550001")
                    .direccion(new DireccionEntity("San Martin", 100, "Mar del Plata", "Buenos Aires"))
                    .sector(sectorAdmin)
                    .rol(rolNegocioGerente)
                    .usuario(usuarioGerente)
                    .build();

            empleadosRepositorio.save(gerentePrueba);
            log.info("Gerente de prueba creado: gerente_prueba");
        }


        // ya configuramos la temporada
        if (configTemporadaRepository.count() == 0) {
            configTemporadaRepository.save(ConfiguracionTemporadaEntity.builder()
                    .inicioTemporada(LocalDate.of(2027, 12, 1))
                    .fin_temporada(LocalDate.of(2028, 4, 15))
                    .build());
            log.info("Configuracion de temporada cargada.");
        }

        log.info("Base de datos levantada con exito");
    }
}