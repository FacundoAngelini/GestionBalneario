package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.ResetearContraseniaTokenEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IResetearContraseniaTokenRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * POST /auth/contrasenia-olvidada: sin 404 ni 409 cuando la cuenta no existe (no revela usuarios)
 * y el mail sale con notificador.despuesDelCommit. Sin base de datos.
 */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceResetContraseniaTest {

    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private IResetearContraseniaTokenRepository resetTokenRepositorio;
    @Mock private EmailService emailService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private ClientesRepository clientesRepository;
    @Mock private EmpleadosRepositorio empleadosRepositorio;
    @Mock private Notificador notificador;

    @InjectMocks private UsuarioService servicio;

    @Test
    void usuarioInexistenteNoLanzaNiEnviaNada() {
        when(credencialRepositorio.findByNombreUsuario("nadie")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> servicio.solicitarResetContrasenia("nadie"));

        verifyNoInteractions(resetTokenRepositorio, notificador, emailService);
    }

    @Test
    void credencialSinUsuarioNoLanzaNiEnviaNada() {
        CredencialEntity huerfana = CredencialEntity.builder().nombreUsuario("huerfana").enabled(true).build();
        when(credencialRepositorio.findByNombreUsuario("huerfana")).thenReturn(Optional.of(huerfana));

        assertDoesNotThrow(() -> servicio.solicitarResetContrasenia("huerfana"));

        verifyNoInteractions(resetTokenRepositorio, notificador, emailService);
    }

    @Test
    void cuentaDeshabilitadaNoRecibeMail() {
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencialDeCliente(false)));

        assertDoesNotThrow(() -> servicio.solicitarResetContrasenia("mgomez"));

        verifyNoInteractions(resetTokenRepositorio, notificador, emailService);
    }

    @Test
    void cuentaActivaGeneraTokenYProgramaElMailTrasElCommit() {
        CredencialEntity credencial = credencialDeCliente(true);
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));

        servicio.solicitarResetContrasenia("mgomez");

        // Verifica: borra el token anterior y lo manda a la base (flush) ANTES de guardar el nuevo,
        // porque credencial_id es único y si no el INSERT choca con la fila vieja
        ArgumentCaptor<ResetearContraseniaTokenEntity> token = ArgumentCaptor.forClass(ResetearContraseniaTokenEntity.class);
        InOrder orden = inOrder(resetTokenRepositorio);
        orden.verify(resetTokenRepositorio).deleteByCredencial(credencial);
        orden.verify(resetTokenRepositorio).flush();
        orden.verify(resetTokenRepositorio).save(token.capture());

        // Verifica: el mail no salió todavía, quedó programado para después del commit
        ArgumentCaptor<Runnable> accion = ArgumentCaptor.forClass(Runnable.class);
        verify(notificador).despuesDelCommit(eq("reset de contraseña"), accion.capture());
        verify(emailService, never()).enviarResetContrasenia(any(), any(), any());

        accion.getValue().run();
        verify(emailService).enviarResetContrasenia("mgomez@example.com", "mgomez", token.getValue().getToken());
    }

    private static CredencialEntity credencialDeCliente(boolean habilitada) {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setCliente(ClienteEntity.builder().email("mgomez@example.com").nombre("María").usuario(usuario).build());
        CredencialEntity credencial = CredencialEntity.builder()
                .nombreUsuario("mgomez").enabled(habilitada).usuario(usuario).build();
        usuario.setCredencial(credencial);
        return credencial;
    }
}
