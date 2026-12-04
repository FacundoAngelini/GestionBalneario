package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IResetearContraseniaTokenRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosUsuarioOlvidadoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * "Olvidé mi usuario" (POST /auth/usuario-olvidado). Sin base de datos: repositorios, notificador y
 * servicio de mail falsos. El mail se programa con notificador.despuesDelCommit; para ver qué se
 * mandaría, se captura la acción y se ejecuta a mano (como haría el listener tras el commit).
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceUsuarioOlvidadoTest {

    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private IResetearContraseniaTokenRepository resetTokenRepositorio;
    @Mock private EmailService emailService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private ClientesRepository clientesRepository;
    @Mock private EmpleadosRepositorio empleadosRepositorio;
    @Mock private Notificador notificador;

    @InjectMocks private UsuarioService servicio;

    private static final String EMAIL = "mgomez@example.com";

    @Test
    void clienteActivoRecibeSuNombreDeUsuarioTrasElCommit() {
        // Prepara: un cliente con cuenta activa
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.of(cliente("María", "mgomez", true)));
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // Ejecuta
        servicio.enviarUsuarioOlvidado(EMAIL);

        // Verifica: se programó una notificación y el mail todavía no salió
        List<Runnable> acciones = accionesProgramadas(1);
        verifyNoInteractions(emailService);

        // Ejecuta la acción como el listener tras el commit y verifica los datos del mail
        acciones.get(0).run();
        verify(emailService).enviarUsuarioOlvidado(new DatosUsuarioOlvidadoEmail(EMAIL, "María", "mgomez"));
    }

    @Test
    void empleadoActivoRecibeSuNombreDeUsuario() {
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(empleado("Juan", "jperez", true)));

        servicio.enviarUsuarioOlvidado(EMAIL);

        accionesProgramadas(1).get(0).run();
        verify(emailService).enviarUsuarioOlvidado(new DatosUsuarioOlvidadoEmail(EMAIL, "Juan", "jperez"));
    }

    @Test
    void emailInexistenteNoLanzaNiEnviaNada() {
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> servicio.enviarUsuarioOlvidado(EMAIL));

        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void cuentaDeshabilitadaNoRecibeMail() {
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.of(cliente("María", "mgomez", false)));
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> servicio.enviarUsuarioOlvidado(EMAIL));

        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void cuentaSinCredencialNoRecibeMail() {
        ClienteEntity sinCredencial = ClienteEntity.builder().email(EMAIL).nombre("María").usuario(new UsuarioEntity()).build();
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.of(sinCredencial));
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> servicio.enviarUsuarioOlvidado(EMAIL));

        verifyNoInteractions(notificador, emailService);
    }

    @Test
    void emailDeClienteYDeEmpleadoMandaUnMailPorCuenta() {
        when(clientesRepository.findByEmail(EMAIL)).thenReturn(Optional.of(cliente("María", "mgomez", true)));
        when(empleadosRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(empleado("María", "mgomez.staff", true)));

        servicio.enviarUsuarioOlvidado(EMAIL);

        accionesProgramadas(2).forEach(Runnable::run);
        verify(emailService).enviarUsuarioOlvidado(new DatosUsuarioOlvidadoEmail(EMAIL, "María", "mgomez"));
        verify(emailService).enviarUsuarioOlvidado(new DatosUsuarioOlvidadoEmail(EMAIL, "María", "mgomez.staff"));
    }

    @Test
    void elEmailSeBuscaSinEspaciosAlrededor() {
        when(clientesRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(empleadosRepositorio.findByEmail(anyString())).thenReturn(Optional.empty());

        servicio.enviarUsuarioOlvidado("  " + EMAIL + "  ");

        verify(clientesRepository).findByEmail(EMAIL);
        verify(empleadosRepositorio).findByEmail(EMAIL);
    }

    // ---------------------------------------------------------------

    private List<Runnable> accionesProgramadas(int cantidad) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador, times(cantidad)).despuesDelCommit(eq("usuario olvidado"), captor.capture());
        assertEquals(cantidad, captor.getAllValues().size());
        return captor.getAllValues();
    }

    private static UsuarioEntity usuarioCon(String nombreUsuario, boolean habilitada) {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCredencial(CredencialEntity.builder().nombreUsuario(nombreUsuario).enabled(habilitada).build());
        return usuario;
    }

    private static ClienteEntity cliente(String nombre, String nombreUsuario, boolean habilitada) {
        return ClienteEntity.builder().email(EMAIL).nombre(nombre).usuario(usuarioCon(nombreUsuario, habilitada)).build();
    }

    private static EmpleadoEntity empleado(String nombre, String nombreUsuario, boolean habilitada) {
        return EmpleadoEntity.builder().email(EMAIL).nombre(nombre).usuario(usuarioCon(nombreUsuario, habilitada)).build();
    }
}
