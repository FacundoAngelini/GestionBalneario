package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.RestAuthenticationEntryPoint;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtAuthenticationFilter;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.JWT.TokenRevocadoServicio;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Los tres errores de la capa de seguridad (filtro JWT, entry point y 403) responden con la forma de
 * ErrorResponse, con la clave "message", JSON válido aunque la URI traiga comillas, y sin el texto de la excepción.
 */
class RespuestasErrorSeguridadTest {

    /** Una URI con comillas y llaves: con String.format rompía el JSON o inyectaba claves. */
    private static final String URI_MALICIOSA = "/api/v1/x\"},\"inyectado\":\"si";
    private static final Set<String> FORMA_ERROR_RESPONSE = Set.of("status", "message", "path", "timestamp");

    private final JsonMapper json = JsonMapper.builder().build();

    private JsonNode leer(MockHttpServletResponse respuesta) throws Exception {
        assertTrue(respuesta.getContentType().startsWith("application/json"));
        JsonNode cuerpo = json.readTree(respuesta.getContentAsString());
        Set<String> claves = new HashSet<>(cuerpo.propertyNames());
        assertEquals(FORMA_ERROR_RESPONSE, claves, "misma forma que ErrorResponse, sin claves inyectadas");
        assertEquals(URI_MALICIOSA, cuerpo.get("path").asString(), "la URI se escapa, no se interpreta");
        return cuerpo;
    }

    @Test
    void filtroJwtConTokenInvalido() throws Exception {
        TokenRevocadoServicio tokenRevocado = mock(TokenRevocadoServicio.class);
        when(tokenRevocado.estaRevocado("token")).thenReturn(true);
        JwtService jwtService = mock(JwtService.class);
        when(jwtService.esTokenDeAcceso("token")).thenReturn(true);
        JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(jwtService, tokenRevocado);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", URI_MALICIOSA);
        request.addHeader("Authorization", "Bearer token");
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filtro.doFilter(request, respuesta, new MockFilterChain());

        assertEquals(401, respuesta.getStatus());
        JsonNode cuerpo = leer(respuesta);
        assertEquals(401, cuerpo.get("status").asInt());
        assertEquals("Token JWT inválido o expirado", cuerpo.get("message").asString());
    }

    @Test
    void entryPointNoDevuelveElMensajeDeLaExcepcion() throws Exception {
        AuthenticationException ex = new AuthenticationException("detalle interno del proveedor") { };
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint().commence(new MockHttpServletRequest("GET", URI_MALICIOSA), respuesta, ex);

        assertEquals(401, respuesta.getStatus());
        JsonNode cuerpo = leer(respuesta);
        assertEquals(401, cuerpo.get("status").asInt());
        assertEquals("Error de autenticación", cuerpo.get("message").asString());
        assertFalse(respuesta.getContentAsString().contains("detalle interno"));
    }

    @Test
    void accesoDenegadoUsaLaMismaForma() throws Exception {
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        SecurityConfig.accesoDenegado(new MockHttpServletRequest("DELETE", URI_MALICIOSA), respuesta,
                new AccessDeniedException("detalle interno"));

        assertEquals(403, respuesta.getStatus());
        JsonNode cuerpo = leer(respuesta);
        assertEquals(403, cuerpo.get("status").asInt());
        assertEquals("Acceso denegado. No tenés los permisos necesarios para este recurso.", cuerpo.get("message").asString());
        assertFalse(respuesta.getContentAsString().contains("detalle interno"));
    }
}
