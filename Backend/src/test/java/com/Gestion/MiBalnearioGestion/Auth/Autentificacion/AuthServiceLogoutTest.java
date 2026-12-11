package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.AuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IdentidadCuenta;
import com.Gestion.MiBalnearioGestion.Auth.JWT.*;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Cerrar la sesión deja inservibles los dos tokens. Filtro y tokens reales; solo los repositorios son falsos. */
class AuthServiceLogoutTest {

    private final CredencialRepositorio credenciales = mock(CredencialRepositorio.class);
    private final TokenRevocadoRepository revocados = mock(TokenRevocadoRepository.class);
    private final JwtService jwt = new JwtService();
    private final TokenRevocadoServicio tokenRevocado = new TokenRevocadoServicio(revocados, jwt, credenciales);
    private final JwtAuthenticationFilter filtro = new JwtAuthenticationFilter(jwt, tokenRevocado);
    private final AuthService servicio =
            new AuthService(credenciales, null, null, null, null, jwt, null, null, null, null, tokenRevocado, null);

    private String acceso;
    private String refresh;
    private CredencialEntity credencial;

    @BeforeEach
    void sesionAbierta() {
        ReflectionTestUtils.setField(jwt, "jwtSecretKey", "secreto-solo-para-tests-9f3c1a7e5b2d8046-abcdef");
        ReflectionTestUtils.setField(jwt, "jwtExpiration", 900_000L);
        ReflectionTestUtils.setField(jwt, "refreshTokenExpiration", 604_800_000L);
        credencial = CredencialEntity.builder().nombreUsuario("mgomez").enabled(true).build();
        acceso = jwt.generateToken(credencial);
        refresh = jwt.generateRefreshToken(credencial);
        credencial.setRefreshToken(refresh);
        when(credenciales.findByNombreUsuario("mgomez")).thenReturn(Optional.of(credencial));
        when(credenciales.findIdentidadByNombreUsuario("mgomez"))
                .thenReturn(Optional.of(new IdentidadCuenta(null, null)));

        Set<String> hashes = new HashSet<>();
        when(revocados.save(any())).thenAnswer(i -> {
            TokenRevocadoEntity fila = i.getArgument(0);
            hashes.add(fila.getTokenHash());
            return fila;
        });
        when(revocados.existsByTokenHash(anyString())).thenAnswer(i -> hashes.contains(i.<String>getArgument(0)));
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void antesDelLogoutSoloElTokenDeAccesoPasaElFiltro() throws Exception {
        assertEquals(200, estadoAlUsar(acceso));
        SecurityContextHolder.clearContext();
        assertEquals(401, estadoAlUsar(refresh));
    }

    @Test
    void despuesDelLogoutNoSirveNingunoDeLosDos() throws Exception {
        servicio.logout("Bearer " + acceso);

        assertEquals(401, estadoAlUsar(acceso));
        assertEquals(401, estadoAlUsar(refresh));
        assertNull(credencial.getRefreshToken());
        assertThrows(DatosInvalidoException.class, () -> servicio.refreshAccessToken(refresh));
    }

    private int estadoAlUsar(String token) throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", "/api/v1/usuarios/me");
        pedido.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filtro.doFilter(pedido, respuesta, new MockFilterChain());
        return respuesta.getStatus();
    }
}
