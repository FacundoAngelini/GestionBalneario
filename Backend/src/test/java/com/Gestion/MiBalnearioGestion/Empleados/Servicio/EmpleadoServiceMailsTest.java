package com.Gestion.MiBalnearioGestion.Empleados.Servicio;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Repositorio.RolesRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Roles;
import com.Gestion.MiBalnearioGestion.Auth.Roles.RolesEntity;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosEmpleadoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.DTO.CambioEstadoEmpleadoDTO;
import com.Gestion.MiBalnearioGestion.Empleados.DTO.CredencialInicialDTO;
import com.Gestion.MiBalnearioGestion.Empleados.DTO.EmpleadoDTO;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.*;
import com.Gestion.MiBalnearioGestion.Empleados.Mapper.EmpleadoMapper;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.RolRepositorio;
import com.Gestion.MiBalnearioGestion.Sector.Entity.SectorEntity;
import com.Gestion.MiBalnearioGestion.Sector.Repositorio.SectorRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Repository.UsuarioRepository;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Mails de la cuenta de un empleado, programados tras el commit. Sin base de datos:
 * se captura la acción de notificador.despuesDelCommit y se ejecuta a mano.
 */
@ExtendWith(MockitoExtension.class)
class EmpleadoServiceMailsTest {

    @Mock private EmpleadosRepositorio empleadosRepositorio;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private CredencialRepositorio credentialsRepository;
    @Mock private RolesRepositorio rolesRepository;
    @Mock private RolRepositorio rolRepository;
    @Mock private SectorRepositorio sectorRepository;
    @Mock private EmpleadoMapper empleadoMapper;
    @Mock private IUsuarioService usuarioService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private EmailService emailService;
    @Mock private EmpleadoAuditoria auditoria;
    @Spy private JerarquiaEmpleados jerarquia = new JerarquiaEmpleados();
    @Mock private ActorActual actorActual;
    @Mock private Notificador notificador;

    @InjectMocks private EmpleadoService servicio;

    private static final UUID ID = UUID.randomUUID();
    private static final UUID SECTOR_ID = UUID.randomUUID();
    private static final DatosEmpleadoEmail DATOS =
            new DatosEmpleadoEmail("jperez@example.com", "Juan", "jperez", "CAJERO", "Playa Norte");

    @BeforeEach
    void actuaUnAdministrador() {
        doReturn(JerarquiaEmpleados.NIVEL_ADMIN).when(jerarquia).nivelActor();
    }

    // ---------------------------------------------------------------- alta

    @Test
    void altaProgramaLaBienvenidaTrasElCommit() {
        SectorEntity sector = SectorEntity.builder().publicId(SECTOR_ID).nombre("Playa Norte").build();
        when(sectorRepository.findByPublicId(SECTOR_ID)).thenReturn(Optional.of(sector));
        when(rolesRepository.findByRole(Roles.ROLE_CAJERO)).thenReturn(Optional.of(RolesEntity.builder().role(Roles.ROLE_CAJERO).build()));
        when(rolRepository.findByTipoRol(EtipoRol.CAJERO)).thenReturn(Optional.of(RolEntity.builder().tipoRol(EtipoRol.CAJERO).build()));
        when(usuarioRepository.save(any(UsuarioEntity.class))).thenAnswer(i -> i.getArgument(0));
        EmpleadoDTO dto = altaDTO();
        when(empleadoMapper.convertToEntity(dto)).thenReturn(EmpleadoEntity.builder()
                .publicId(ID).nombre("Juan").email("jperez@example.com").estadoEmpleado(EEstadoEmpleado.ACTIVO).build());
        when(empleadosRepositorio.save(any(EmpleadoEntity.class))).thenAnswer(i -> i.getArgument(0));

        servicio.crearEmpleado(dto);

        verifyNoInteractions(emailService);
        accionProgramada("bienvenida de empleado").run();
        verify(emailService).bienvenidaEmpleado(DATOS);
    }

    // ------------------------------------------------------- cambio de estado

    @Test
    void bajaDesactivaLaCuentaYAvisaTrasElCommit() {
        EmpleadoEntity empleado = empleado(EEstadoEmpleado.ACTIVO);

        servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(EEstadoEmpleado.INACTIVO, "  Fin de temporada  "));

        assertEquals(EEstadoEmpleado.INACTIVO, empleado.getEstadoEmpleado());
        verify(usuarioService).desactivarCuenta(empleado.getUsuario()); // ya corta las sesiones
        verify(usuarioService, never()).cerrarSesionesAbiertas(any());
        verify(auditoria).registrar(empleado, EAccionEmpleado.BAJA, "Fin de temporada", "ACTIVO → INACTIVO");
        verifyNoInteractions(emailService);

        accionProgramada("empleado dado de baja").run();
        verify(emailService).empleadoDadoDeBaja(DATOS);
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void reactivacionHabilitaLaCuentaYAvisaTrasElCommit() {
        EmpleadoEntity empleado = empleado(EEstadoEmpleado.INACTIVO);

        servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(EEstadoEmpleado.ACTIVO, "Vuelve a trabajar"));

        assertEquals(EEstadoEmpleado.ACTIVO, empleado.getEstadoEmpleado());
        verify(usuarioService).reactivarCuenta(empleado.getUsuario());
        verify(usuarioService, never()).cerrarSesionesAbiertas(any()); // sus sesiones se cortaron en la baja
        verify(auditoria).registrar(empleado, EAccionEmpleado.REACTIVADO, "Vuelve a trabajar", "INACTIVO → ACTIVO");
        verifyNoInteractions(emailService);

        accionProgramada("empleado reactivado").run();
        verify(emailService).empleadoReactivado(DATOS);
        verifyNoMoreInteractions(emailService);
    }

    @ParameterizedTest
    @CsvSource({
            "ACTIVO, SUSPENDIDO, Llegadas tarde",
            "ACTIVO, VACACIONES, ''",
            "VACACIONES, LICENCIA, Licencia médica",
            "SUSPENDIDO, ACTIVO, ''",
            "LICENCIA, ACTIVO, ''"
    })
    void cambioDeEstadoAvisaConElEstadoNuevoSinTocarLaCuenta(EEstadoEmpleado actual, EEstadoEmpleado nuevo, String motivo) {
        EmpleadoEntity empleado = empleado(actual);

        servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(nuevo, motivo));

        assertEquals(nuevo, empleado.getEstadoEmpleado());
        verify(usuarioService, never()).desactivarCuenta(any());
        verify(usuarioService, never()).reactivarCuenta(any());
        verify(usuarioService).cerrarSesionesAbiertas(empleado.getUsuario()); // el token vigente trae el estado anterior
        verify(auditoria).registrar(eq(empleado), eq(EAccionEmpleado.ESTADO_CAMBIADO), any(), eq(actual + " → " + nuevo));
        verifyNoInteractions(emailService);

        accionProgramada("estado de empleado cambiado").run();
        verify(emailService).estadoEmpleadoCambiado(DATOS, nuevo);
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void mismoEstadoSeRechazaSinMail() {
        empleado(EEstadoEmpleado.VACACIONES);

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(EEstadoEmpleado.VACACIONES, null)));

        verify(usuarioService, never()).cerrarSesionesAbiertas(any());
        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void dadoDeBajaSoloPuedeVolverAActivoYNoAvisa() {
        empleado(EEstadoEmpleado.INACTIVO);

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(EEstadoEmpleado.SUSPENDIDO, "Motivo válido")));

        verify(usuarioService, never()).reactivarCuenta(any());
        verify(usuarioService, never()).cerrarSesionesAbiertas(any());
        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void suspensionSinMotivoSeRechazaSinMail() {
        EmpleadoEntity empleado = empleado(EEstadoEmpleado.ACTIVO);

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarEstado(ID, new CambioEstadoEmpleadoDTO(EEstadoEmpleado.SUSPENDIDO, " ab ")));

        assertEquals(EEstadoEmpleado.ACTIVO, empleado.getEstadoEmpleado());
        verify(usuarioService, never()).cerrarSesionesAbiertas(any());
        verifyNoInteractions(notificador, emailService);
    }

    // ---------------------------------------------------------------

    private Runnable accionProgramada(String descripcion) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador, times(1)).despuesDelCommit(eq(descripcion), captor.capture());
        return captor.getValue();
    }

    /** Un cajero con su cuenta, función y sector, que devuelve el repositorio. */
    private EmpleadoEntity empleado(EEstadoEmpleado estado) {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCredencial(CredencialEntity.builder()
                .nombreUsuario("jperez")
                .enabled(estado != EEstadoEmpleado.INACTIVO)
                .usuario(usuario)
                .roles(Set.of(RolesEntity.builder().role(Roles.ROLE_CAJERO).build()))
                .build());
        EmpleadoEntity empleado = EmpleadoEntity.builder()
                .publicId(ID).nombre("Juan").apellido("Pérez").email("jperez@example.com")
                .estadoEmpleado(estado)
                .rol(RolEntity.builder().tipoRol(EtipoRol.CAJERO).build())
                .sector(SectorEntity.builder().publicId(SECTOR_ID).nombre("Playa Norte").build())
                .usuario(usuario)
                .build();
        usuario.setEmpleado(empleado);
        when(empleadosRepositorio.findByPublicId(ID)).thenReturn(Optional.of(empleado));
        lenient().when(empleadosRepositorio.save(empleado)).thenReturn(empleado);
        return empleado;
    }

    private static EmpleadoDTO altaDTO() {
        EmpleadoDTO dto = new EmpleadoDTO();
        dto.setNombre("Juan");
        dto.setApellido("Pérez");
        dto.setDni(30_123_456);
        dto.setEmail("jperez@example.com");
        dto.setCuit("20-30123456-7");
        dto.setTelefono("2235551234");
        dto.setSueldo(500_000.0);
        dto.setRolSolicitado("ROLE_CAJERO");
        dto.setSectorPublicId(SECTOR_ID);
        dto.setCredencial(new CredencialInicialDTO("jperez", "Clave#2026"));
        return dto;
    }
}
