package com.Gestion.MiBalnearioGestion.Auth.JWT;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** El filtro rechaza con 401 los tokens revocados los emitidos antes del corte de sesiones, los que no son de acceso y los de otra cuenta. */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock private JwtService jwtService;
    @Mock private TokenRevocadoServicio tokenRevocado;

    @InjectMocks private JwtAuthenticationFilter filtro;

    private static final String TOKEN = "token-de-prueba";

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenQueNoEsDeAccesoDa401SinConsultarLaBase() throws Exception {
        when(jwtService.esTokenDeAcceso(TOKEN)).thenReturn(false);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(conToken(), respuesta, cadena);

        assertEquals(401, respuesta.getStatus());
        assertNull(cadena.getRequest(), "la petición no llega al controlador");
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(tokenRevocado);
    }

    @Test
    void tokenDeOtraCuentaDa401() throws Exception {
        when(jwtService.esTokenDeAcceso(TOKEN)).thenReturn(true);
        when(tokenRevocado.esDeOtraCuenta(TOKEN)).thenReturn(true);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(conToken(), respuesta, cadena);

        assertEquals(401, respuesta.getStatus());
        assertNull(cadena.getRequest());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenAnteriorAlCorteDa401YNoSigueLaCadena() throws Exception {
        when(jwtService.esTokenDeAcceso(TOKEN)).thenReturn(true);
        when(tokenRevocado.estaRevocado(TOKEN)).thenReturn(false);
        when(tokenRevocado.emitidoAntesDelCorte(TOKEN)).thenReturn(true);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(conToken(), respuesta, cadena);

        assertEquals(401, respuesta.getStatus());
        assertNull(cadena.getRequest(), "la petición no llega al controlador");
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void tokenRevocadoSigueDando401() throws Exception {
        when(jwtService.esTokenDeAcceso(TOKEN)).thenReturn(true);
        when(tokenRevocado.estaRevocado(TOKEN)).thenReturn(true);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filtro.doFilter(conToken(), respuesta, new MockFilterChain());

        assertEquals(401, respuesta.getStatus());
    }

    @Test
    void tokenPosteriorAlCorteAutenticaConLosRolesDelToken() throws Exception {
        when(jwtService.esTokenDeAcceso(TOKEN)).thenReturn(true);
        when(tokenRevocado.estaRevocado(TOKEN)).thenReturn(false);
        when(tokenRevocado.emitidoAntesDelCorte(TOKEN)).thenReturn(false);
        when(jwtService.extractUsername(TOKEN)).thenReturn("jperez");
        List<GrantedAuthority> roles = List.of(new SimpleGrantedAuthority("ROLE_RESTRINGIDO"));
        when(jwtService.extractAuthorities(TOKEN)).thenReturn(roles);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(conToken(), respuesta, cadena);

        assertEquals(200, respuesta.getStatus());
        assertNotNull(cadena.getRequest(), "la petición sigue al controlador");
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertEquals("jperez", auth.getName());
        assertEquals(List.of("ROLE_RESTRINGIDO"), auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }

    @Test
    void sinTokenNoConsultaNada() throws Exception {
        MockFilterChain cadena = new MockFilterChain();

        filtro.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), cadena);

        assertNotNull(cadena.getRequest());
        verifyNoInteractions(tokenRevocado, jwtService);
    }

    private static MockHttpServletRequest conToken() {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", "/api/v1/pagos/pedido/x");
        pedido.addHeader("Authorization", "Bearer " + TOKEN);
        return pedido;
    }
}
