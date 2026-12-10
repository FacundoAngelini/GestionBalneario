package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Desactivar una cuenta (cliente o empleado) la deshabilita, le quita el refresh token y corta las sesiones abiertas. */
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
        assertMarcaDeCorteReciente(credencial);
        verify(credencialRepositorio).save(credencial);
    }

    @Test
    void cerrarSesionesMarcaElCorteSinTocarLaCuentaNiElRefresh() {
        UsuarioEntity usuario = new UsuarioEntity();
        CredencialEntity credencial = CredencialEntity.builder()
                .nombreUsuario("jperez").enabled(true).refreshToken("refresh-vigente").usuario(usuario).build();
        when(credencialRepositorio.findByUsuario(usuario)).thenReturn(Optional.of(credencial));

        servicio.cerrarSesionesAbiertas(usuario);

        assertTrue(credencial.isEnabled());
        assertEquals("refresh-vigente", credencial.getRefreshToken(), "con el refresh obtiene un token con el estado nuevo");
        assertMarcaDeCorteReciente(credencial);
        verify(credencialRepositorio).save(credencial);
    }

    /** La marca existe, es de ahora y está truncada a segundos (como el iat del JWT). */
    private static void assertMarcaDeCorteReciente(CredencialEntity credencial) {
        Instant marca = credencial.getSesionesValidasDesde();
        assertNotNull(marca);
        assertEquals(0, marca.getNano());
        assertTrue(Duration.between(marca, Instant.now()).abs().getSeconds() <= 2);
    }
}
