package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthRequest;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.AuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.CuentaDadaDeBajaException;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Login de una cuenta deshabilitada (G.2). El AuthenticationManager solo lanza DisabledException
 * con la contraseña correcta (ProveedorDeCredencialesTest); acá se decide qué error ve cada uno.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceLoginTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private JwtService jwtService;

    @InjectMocks private AuthService servicio;

    private static final AuthRequest LOGIN = new AuthRequest("mgomez", "Segura2026!");

    @Test
    void clienteDadoDeBajaRecibeElErrorEspecifico() {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("deshabilitada"));
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencialDeCliente(false)));

        assertThrows(CuentaDadaDeBajaException.class, () -> servicio.authenticate(LOGIN));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void empleadoDeshabilitadoSigueConElErrorDeSiempre() {
        UsuarioEntity usuario = new UsuarioEntity();
        usuario.setEmpleado(new EmpleadoEntity());
        CredencialEntity credencial = CredencialEntity.builder().nombreUsuario("mgomez").enabled(false).usuario(usuario).build();
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("deshabilitada"));
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));

        assertThrows(DisabledException.class, () -> servicio.authenticate(LOGIN));
    }

    @Test
    void contraseniaIncorrectaNoConsultaLaCuenta() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("mal"));

        assertThrows(BadCredentialsException.class, () -> servicio.authenticate(LOGIN));
        verifyNoInteractions(credencialRepositorio);
    }

    private static CredencialEntity credencialDeCliente(boolean activo) {
        UsuarioEntity usuario = new UsuarioEntity();
        CredencialEntity credencial = CredencialEntity.builder().nombreUsuario("mgomez").enabled(activo).usuario(usuario).build();
        usuario.setCredencial(credencial);
        usuario.setCliente(ClienteEntity.builder().estado(activo).usuario(usuario).build());
        return credencial;
    }
}
