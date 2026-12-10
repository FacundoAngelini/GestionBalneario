package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.CuentaDadaDeBajaException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;

import static org.junit.jupiter.api.Assertions.*;

/** Respuestas del login con cuenta dada de baja y de los conflictos de solicitudes (G.2). */
class GlobalExcepcionHandlerCuentaTest {

    private final GlobalExcepcionHandler handler = new GlobalExcepcionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");

    @Test
    void cuentaDadaDeBajaEs403ConCodigo() {
        ResponseEntity<ErrorResponse> r = handler.handleCuentaDadaDeBaja(new CuentaDadaDeBajaException(), request);
        assertEquals(403, r.getStatusCode().value());
        assertEquals("CUENTA_DADA_DE_BAJA", r.getBody().getCodigo());
    }

    @Test
    void credencialesIncorrectasNoLlevanCodigo() {
        ResponseEntity<ErrorResponse> r = handler.handleCredenciales(new BadCredentialsException("x"), request);
        assertEquals(401, r.getStatusCode().value());
        assertEquals("Usuario o contraseña incorrecta", r.getBody().getMessage());
        assertNull(r.getBody().getCodigo());
    }

    @Test
    void conflictoEs409ConElMensajeTalCual() {
        ResponseEntity<ErrorResponse> r = handler.handleConflicto(new ConflictoException("Ya fue resuelta"), request);
        assertEquals(409, r.getStatusCode().value());
        assertEquals("Ya fue resuelta", r.getBody().getMessage());
    }
}
