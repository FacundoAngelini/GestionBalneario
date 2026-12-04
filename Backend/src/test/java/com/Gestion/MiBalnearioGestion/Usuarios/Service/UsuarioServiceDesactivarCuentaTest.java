package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Desactivar una cuenta (cliente o empleado) la deshabilita y le quita el refresh token. */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceDesactivarCuentaTest {

    @Mock private CredencialRepositorio credencialRepositorio;

    @InjectMocks private UsuarioService servicio;

    @Test
    void desactivarDeshabilitaYBorraElRefreshToken() {
        UsuarioEntity usuario = new UsuarioEntity();
        CredencialEntity credencial = CredencialEntity.builder()
                .nombreUsuario("mgomez").enabled(true).refreshToken("refresh-vigente").usuario(usuario).build();
        when(credencialRepositorio.findByUsuario(usuario)).thenReturn(Optional.of(credencial));

        servicio.desactivarCuenta(usuario);

        assertFalse(credencial.isEnabled());
        assertNull(credencial.getRefreshToken());
        verify(credencialRepositorio).save(credencial);
    }
}
