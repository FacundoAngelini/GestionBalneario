package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.AuthService;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.IAuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.NewAccountRequest;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.JWT.TokenRevocadoServicio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Repositorio.RolesRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Roles;
import com.Gestion.MiBalnearioGestion.Auth.Roles.RolesEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Service.ClienteAuditoria;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosBienvenidaClienteEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.NotificacionListener;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Usuarios.Mapper.UsuarioMapper;
import com.Gestion.MiBalnearioGestion.Usuarios.Repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Mail de bienvenida del registro: sale solo si la transacción se confirma (ADR 0002).
 * El {@code @Transactional} de AuthService, el Notificador y el NotificacionListener son los reales;
 * la base (un gestor de transacciones falso), los repositorios y el mail están simulados.
 */
class AuthServiceRegistroMailTest {

    private AnnotationConfigApplicationContext contexto;
    private IAuthService servicio;
    private EmailService emailService;
    private TransaccionFalsa transaccion;

    @BeforeEach
    void preparar() {
        contexto = new AnnotationConfigApplicationContext(Config.class);
        servicio = contexto.getBean(IAuthService.class);
        emailService = contexto.getBean(EmailService.class);
        transaccion = contexto.getBean(TransaccionFalsa.class);
    }

    @AfterEach
    void cerrar() {
        contexto.close();
    }

    @Test
    void siLaTransaccionSeConfirmaElMailSaleDespuesDelCommit() {
        transaccion.alConfirmar = () -> verifyNoInteractions(emailService);

        servicio.register(solicitud());

        assertEquals(1, transaccion.commits);
        verify(emailService, times(1)).BienvenidaClienteRegistro(new DatosBienvenidaClienteEmail("ana@example.com", "Ana"));
        verifyNoMoreInteractions(emailService);
    }

    @Test
    void siFallaElCommitNoSaleElMail() {
        transaccion.alConfirmar = () -> {
            throw new DataIntegrityViolationException("email repetido");
        };

        assertThrows(DataIntegrityViolationException.class, () -> servicio.register(solicitud()));

        verifyNoInteractions(emailService);
    }

    @Test
    void siElRegistroFallaHaceRollbackYNoSaleElMail() {
        doThrow(new IllegalStateException("falla al auditar"))
                .when(contexto.getBean(ClienteAuditoria.class)).registrarComo(any(), any(), any(), any(), any());

        assertThrows(IllegalStateException.class, () -> servicio.register(solicitud()));

        assertEquals(0, transaccion.commits);
        assertEquals(1, transaccion.rollbacks);
        verifyNoInteractions(emailService);
    }

    private static NewAccountRequest solicitud() {
        return new NewAccountRequest("ana", "Segura2026!", "Ana", "Pérez", "ana@example.com", "542235123456", 38123456);
    }

    /** Transacción sin base: permite hacer fallar el commit. */
    static class TransaccionFalsa extends AbstractPlatformTransactionManager {
        Runnable alConfirmar = () -> { };
        int commits;
        int rollbacks;

        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaccion, TransactionDefinition definicion) { }
        @Override protected void doCommit(DefaultTransactionStatus estado) {
            alConfirmar.run();
            commits++;
        }
        @Override protected void doRollback(DefaultTransactionStatus estado) { rollbacks++; }
    }

    @Configuration
    @EnableTransactionManagement
    @Import({Notificador.class, NotificacionListener.class})
    static class Config {
        @Bean TransaccionFalsa transactionManager() { return new TransaccionFalsa(); }
        @Bean EmailService emailService() { return mock(EmailService.class); }
        @Bean ClienteAuditoria clienteAuditoria() { return mock(ClienteAuditoria.class); }

        @Bean IAuthService authService(EmailService emailService, Notificador notificador, ClienteAuditoria auditoria) {
            RolesRepositorio roles = mock(RolesRepositorio.class);
            when(roles.findByRole(Roles.ROLE_CLIENTE))
                    .thenReturn(Optional.of(RolesEntity.builder().role(Roles.ROLE_CLIENTE).build()));
            return new AuthService(mock(CredencialRepositorio.class), mock(UsuarioRepository.class),
                    mock(AuthenticationManager.class), mock(PasswordEncoder.class), mock(UsuarioMapper.class),
                    mock(JwtService.class), roles, mock(ClientesRepository.class), emailService, notificador,
                    mock(TokenRevocadoServicio.class), auditoria);
        }
    }
}
