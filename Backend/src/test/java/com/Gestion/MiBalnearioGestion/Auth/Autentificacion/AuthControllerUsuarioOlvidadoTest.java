package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.IAuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.ContraseniaOlvidadaDTO;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.ContraseniaResponseDTO;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.UsuarioOlvidadoDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorLogin;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * POST /auth/usuario-olvidado y el límite de recuperación (compartido con /contrasenia-olvidada).
 * Contexto de Spring mínimo con seguridad por método, sin base de datos ni filtro JWT.
 * Límite real con los valores por defecto: 5 por IP cada 15 min y 3 por destino por hora.
 * El contexto se recrea en cada test para que los contadores empiecen en cero.
 */
@SpringJUnitConfig(AuthControllerUsuarioOlvidadoTest.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AuthControllerUsuarioOlvidadoTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IAuthService authService() { return mock(IAuthService.class); }
        @Bean IUsuarioService usuarioService() { return mock(IUsuarioService.class); }
        @Bean LimitadorSolicitudes limitador() { return new LimitadorSolicitudes(5, 15, 3, 60); }
        @Bean AuthController authController(IAuthService a, IUsuarioService u, LimitadorSolicitudes l) {
            return new AuthController(a, u, l, new LimitadorLogin(5, 20, 15));
        }
    }

    @Autowired private AuthController controller;
    @Autowired private IUsuarioService usuarioService;

    @BeforeEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void sinUsuarioLogueadoPasaLaSeguridadYLlegaAlServicio() {
        ResponseEntity<ContraseniaResponseDTO> respuesta =
                controller.usuarioOlvidado(new UsuarioOlvidadoDTO("mgomez@example.com"), desde("10.0.0.1"));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        verify(usuarioService).enviarUsuarioOlvidado("mgomez@example.com");
    }

    @Test
    void laRespuestaEsIdenticaExistaONoElEmail() {
        // El servicio no informa si encontró la cuenta: para el controller ambos casos son iguales.
        ResponseEntity<ContraseniaResponseDTO> existente =
                controller.usuarioOlvidado(new UsuarioOlvidadoDTO("registrado@example.com"), desde("10.0.0.2"));
        ResponseEntity<ContraseniaResponseDTO> inexistente =
                controller.usuarioOlvidado(new UsuarioOlvidadoDTO("nadie@example.com"), desde("10.0.0.2"));

        assertEquals(existente.getStatusCode(), inexistente.getStatusCode());
        assertEquals(existente.getBody(), inexistente.getBody());
        assertEquals(AuthController.MENSAJE_USUARIO_OLVIDADO, existente.getBody().mensaje());
    }

    @Test
    void laSextaSolicitudDeLaMismaIpDa429YNoLlegaAlServicio() {
        for (int i = 1; i <= 5; i++) {
            int n = i;
            assertDoesNotThrow(() -> controller.usuarioOlvidado(
                    new UsuarioOlvidadoDTO("persona" + n + "@example.com"), desde("10.0.0.3")));
        }

        assertThrows(DemasiadasSolicitudesException.class, () -> controller.usuarioOlvidado(
                new UsuarioOlvidadoDTO("persona6@example.com"), desde("10.0.0.3")));
        verify(usuarioService, times(5)).enviarUsuarioOlvidado(anyString());
    }

    @Test
    void laCuartaSolicitudAlMismoEmailDa429AunqueCambieLaIp() {
        for (int i = 1; i <= 3; i++) {
            int n = i;
            assertDoesNotThrow(() -> controller.usuarioOlvidado(
                    new UsuarioOlvidadoDTO("victima@example.com"), desde("10.0.1." + n)));
        }

        // Mismo email con otras mayúsculas y espacios: cuenta como el mismo destino
        assertThrows(DemasiadasSolicitudesException.class, () -> controller.usuarioOlvidado(
                new UsuarioOlvidadoDTO("  Victima@Example.com "), desde("10.0.1.4")));
        verify(usuarioService, times(3)).enviarUsuarioOlvidado(anyString());
    }

    @Test
    void usuarioYContraseniaOlvidadosCompartenElLimitePorIp() {
        for (int i = 1; i <= 3; i++) {
            int n = i;
            assertDoesNotThrow(() -> controller.usuarioOlvidado(
                    new UsuarioOlvidadoDTO("compartido" + n + "@example.com"), desde("10.0.0.4")));
        }
        assertDoesNotThrow(() -> controller.solicitarReset(new ContraseniaOlvidadaDTO("usuario1"), desde("10.0.0.4")));
        assertDoesNotThrow(() -> controller.solicitarReset(new ContraseniaOlvidadaDTO("usuario2"), desde("10.0.0.4")));

        assertThrows(DemasiadasSolicitudesException.class,
                () -> controller.solicitarReset(new ContraseniaOlvidadaDTO("usuario3"), desde("10.0.0.4")));
        verify(usuarioService, times(2)).solicitarResetContrasenia(anyString());
    }

    private static MockHttpServletRequest desde(String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        return request;
    }
}
