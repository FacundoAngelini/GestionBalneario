package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.ResetearContraseniaTokenEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IResetearContraseniaTokenRepository;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Cambiar la contraseña, desde el perfil o con el link del mail, cierra todas las sesiones de la cuenta. */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceCambioContraseniaTest {

    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private IResetearContraseniaTokenRepository resetTokenRepositorio;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private UsuarioService servicio;

    private final UsuarioEntity usuario = new UsuarioEntity();
    private final CredencialEntity credencial = CredencialEntity.builder()
            .nombreUsuario("mgomez").enabled(true).contrasenia("hash-viejo")
            .refreshToken("refresh-vigente").usuario(usuario).build();

    @Test
    void desdeElPerfilCortaLasSesiones() {
        when(credencialRepositorio.findByUsuario(usuario)).thenReturn(Optional.of(credencial));
        when(passwordEncoder.matches("vieja", "hash-viejo")).thenReturn(true);
        when(passwordEncoder.encode("nueva")).thenReturn("hash-nuevo");

        servicio.cambiarContrasenia(usuario, "vieja", "nueva", passwordEncoder);

        assertSesionesCerradas();
    }

    @Test
    void conElLinkDelMailCortaLasSesiones() {
        ResetearContraseniaTokenEntity reset = reset(LocalDateTime.now().plusMinutes(10));
        when(resetTokenRepositorio.findByToken("t")).thenReturn(Optional.of(reset));
        when(passwordEncoder.encode("nueva")).thenReturn("hash-nuevo");

        servicio.resetearContrasenia("t", "nueva");

        assertSesionesCerradas();
        assertTrue(reset.isUsado());
    }

    @Test
    void conLaContraseniaActualIncorrectaNoTocaNada() {
        when(credencialRepositorio.findByUsuario(usuario)).thenReturn(Optional.of(credencial));
        when(passwordEncoder.matches("mala", "hash-viejo")).thenReturn(false);

        assertThrows(DatosInvalidoException.class,
                () -> servicio.cambiarContrasenia(usuario, "mala", "nueva", passwordEncoder));

        assertSinCambios();
    }

    @Test
    void conElLinkVencidoNoTocaNada() {
        when(resetTokenRepositorio.findByToken("t"))
                .thenReturn(Optional.of(reset(LocalDateTime.now().minusMinutes(1))));

        assertThrows(DatosInvalidoException.class, () -> servicio.resetearContrasenia("t", "nueva"));

        assertSinCambios();
    }

    private ResetearContraseniaTokenEntity reset(LocalDateTime expiracion) {
        return ResetearContraseniaTokenEntity.builder()
                .token("t").credencial(credencial).expiracion(expiracion).usado(false).build();
    }

    private void assertSesionesCerradas() {
        assertEquals("hash-nuevo", credencial.getContrasenia());
        assertNull(credencial.getRefreshToken());
        Instant marca = credencial.getSesionesValidasDesde();
        assertNotNull(marca);
        assertEquals(0, marca.getNano(), "truncada a segundos, como el iat del JWT");
        assertTrue(Duration.between(marca, Instant.now()).abs().getSeconds() <= 2);
        verify(credencialRepositorio).save(credencial);
    }

    private void assertSinCambios() {
        assertEquals("hash-viejo", credencial.getContrasenia());
        assertEquals("refresh-vigente", credencial.getRefreshToken());
        assertNull(credencial.getSesionesValidasDesde());
        verify(credencialRepositorio, never()).save(any());
    }
}
