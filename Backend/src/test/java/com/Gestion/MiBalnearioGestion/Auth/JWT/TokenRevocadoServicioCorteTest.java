package com.Gestion.MiBalnearioGestion.Auth.JWT;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IdentidadCuenta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Corte de sesiones: un token emitido antes de la marca de su cuenta ya no vale, ni uno cuyo ID público no es el de la cuenta. */
@ExtendWith(MockitoExtension.class)
class TokenRevocadoServicioCorteTest {

    @Mock private TokenRevocadoRepository repositorio;
    @Mock private JwtService jwtService;
    @Mock private CredencialRepositorio credencialRepositorio;

    @InjectMocks private TokenRevocadoServicio servicio;

    private static final String TOKEN = "token";
    private static final Instant CORTE = Instant.parse("2026-12-04T10:00:00Z");

    @Test
    void tokenEmitidoAntesDelCorteSeRechaza() {
        emitido(CORTE.minusSeconds(1));
        conCorte(Optional.of(CORTE));

        assertTrue(servicio.emitidoAntesDelCorte(TOKEN));
    }

    @Test
    void tokenEmitidoEnElMismoSegundoDelCorteVale() {
        emitido(CORTE);
        conCorte(Optional.of(CORTE));

        assertFalse(servicio.emitidoAntesDelCorte(TOKEN), "un login o refresh justo después del cambio debe funcionar");
    }

    @Test
    void tokenEmitidoDespuesDelCorteVale() {
        emitido(CORTE.plusSeconds(30));
        conCorte(Optional.of(CORTE));

        assertFalse(servicio.emitidoAntesDelCorte(TOKEN));
    }

    @Test
    void cuentaSinCorteNoRechaza() {
        emitido(CORTE.minusSeconds(3600));
        conCorte(Optional.empty());

        assertFalse(servicio.emitidoAntesDelCorte(TOKEN));
    }

    @Test
    void tokenSinFechaDeEmisionNoSeConsulta() {
        when(jwtService.extractIssuedAt(TOKEN)).thenReturn(null);

        assertFalse(servicio.emitidoAntesDelCorte(TOKEN));
        verifyNoInteractions(credencialRepositorio);
    }

    // ----- el nombre de usuario del token ya no es de la misma cuenta -----

    private static final UUID PROPIO = UUID.randomUUID();
    private static final UUID AJENO = UUID.randomUUID();

    @Test
    void elTokenDelClienteODelEmpleadoDeLaCuentaVale() {
        token(PROPIO.toString());
        cuenta(Optional.of(new IdentidadCuenta(PROPIO, null)));
        assertFalse(servicio.esDeOtraCuenta(TOKEN));

        cuenta(Optional.of(new IdentidadCuenta(null, PROPIO)));
        assertFalse(servicio.esDeOtraCuenta(TOKEN));
    }

    @Test
    void siOtraPersonaTomoElNombreElTokenViejoSeRechaza() {
        token(PROPIO.toString());
        cuenta(Optional.of(new IdentidadCuenta(AJENO, null)));

        assertTrue(servicio.esDeOtraCuenta(TOKEN));
    }

    @Test
    void siNadieTieneEseNombreElTokenSeRechaza() {
        when(jwtService.extractUsername(TOKEN)).thenReturn("jperez");
        cuenta(Optional.empty());

        assertTrue(servicio.esDeOtraCuenta(TOKEN), "la cuenta cambió el nombre de usuario");
    }

    @Test
    void cuentaSinFichaValeSoloConUnTokenSinIdPublico() {
        token(null);
        cuenta(Optional.of(new IdentidadCuenta(null, null))); // admin_supremo
        assertFalse(servicio.esDeOtraCuenta(TOKEN));

        cuenta(Optional.of(new IdentidadCuenta(AJENO, null))); // su nombre viejo lo tomó un cliente
        assertTrue(servicio.esDeOtraCuenta(TOKEN));
    }

    private void token(String publicId) {
        when(jwtService.extractUsername(TOKEN)).thenReturn("jperez");
        when(jwtService.extractPublicId(TOKEN)).thenReturn(publicId);
    }

    private void cuenta(Optional<IdentidadCuenta> identidad) {
        when(credencialRepositorio.findIdentidadByNombreUsuario("jperez")).thenReturn(identidad);
    }

    private void emitido(Instant momento) {
        when(jwtService.extractIssuedAt(TOKEN)).thenReturn(Date.from(momento));
        when(jwtService.extractUsername(TOKEN)).thenReturn("jperez");
    }

    private void conCorte(Optional<Instant> corte) {
        when(credencialRepositorio.findSesionesValidasDesdeByNombreUsuario("jperez")).thenReturn(corte);
    }
}
