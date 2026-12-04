package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthResponse;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.AuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.DisabledException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Renovar la sesión (POST /auth/refresh): una cuenta dada de baja no puede renovarla. */
@ExtendWith(MockitoExtension.class)
class AuthServiceRefreshTest {

    @Mock private CredencialRepositorio credencialRepositorio;
    @Mock private JwtService jwtService;

    @InjectMocks private AuthService servicio;

    private static final String REFRESH = "refresh-vigente";

    @Test
    void cuentaHabilitadaRenuevaLaSesion() {
        CredencialEntity credencial = credencial(true);
        when(jwtService.extractUsername(REFRESH)).thenReturn("mgomez");
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));
        when(jwtService.validateRefreshToken(REFRESH, credencial)).thenReturn(true);
        when(jwtService.generateToken(credencial)).thenReturn("access-nuevo");
        when(jwtService.generateRefreshToken(credencial)).thenReturn("refresh-nuevo");

        AuthResponse respuesta = servicio.refreshAccessToken(REFRESH);

        assertEquals("access-nuevo", respuesta.token());
        assertEquals("refresh-nuevo", credencial.getRefreshToken());
    }

    @Test
    void cuentaDeshabilitadaNoRenuevaAunqueElRefreshCoincida() {
        CredencialEntity credencial = credencial(false);
        when(jwtService.extractUsername(REFRESH)).thenReturn("mgomez");
        when(credencialRepositorio.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));

        assertThrows(DisabledException.class, () -> servicio.refreshAccessToken(REFRESH));

        verify(jwtService, never()).generateToken(any());
        verify(credencialRepositorio, never()).save(any());
    }

    private static CredencialEntity credencial(boolean habilitada) {
        return CredencialEntity.builder().nombreUsuario("mgomez").enabled(habilitada).refreshToken(REFRESH).build();
    }
}
