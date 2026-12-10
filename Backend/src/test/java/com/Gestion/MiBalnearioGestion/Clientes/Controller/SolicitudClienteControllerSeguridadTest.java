package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudClienteService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.MensajeDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.RechazoSolicitudDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudReactivacionDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * @PreAuthorize de las solicitudes (G.2): la revisión es de ADMIN, GERENTE y ADMINISTRACION;
 * el pedido de reactivación es público y pasa por el límite antes de llegar al servicio.
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT.
 */
@SpringJUnitConfig(SolicitudClienteControllerSeguridadTest.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SolicitudClienteControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean SolicitudClienteService servicio() { return mock(SolicitudClienteService.class); }
        @Bean LimitadorSolicitudes limitador() { return new LimitadorSolicitudes(5, 15, 3, 60); }
        @Bean SolicitudClienteController gestion(SolicitudClienteService s) { return new SolicitudClienteController(s); }
        @Bean SolicitudReactivacionController publico(SolicitudClienteService s, LimitadorSolicitudes l) {
            return new SolicitudReactivacionController(s, l);
        }
    }

    @Autowired private SolicitudClienteController gestion;
    @Autowired private SolicitudReactivacionController publico;
    @Autowired private SolicitudClienteService servicio;

    @BeforeEach
    void limpiar() {
        reset(servicio);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", null, List.of(new SimpleGrantedAuthority(rol))));
    }

    static Stream<Arguments> endpointsDeGestion() {
        UUID id = UUID.randomUUID();
        return Stream.of(
                Arguments.of("GET /clientes/solicitudes", (Consumer<SolicitudClienteController>) c -> c.listar(null, null)),
                Arguments.of("PUT /{id}/aprobar", (Consumer<SolicitudClienteController>) c -> c.aprobar(id)),
                Arguments.of("PUT /{id}/rechazar", (Consumer<SolicitudClienteController>) c -> c.rechazar(id, new RechazoSolicitudDTO("Motivo válido"))));
    }

    @ParameterizedTest(name = "{0} con ADMIN, GERENTE y ADMINISTRACION: permitido")
    @MethodSource("endpointsDeGestion")
    void elPersonalDeGestionPuedeRevisar(String endpoint, Consumer<SolicitudClienteController> llamada) {
        for (String rol : List.of("ROLE_ADMIN", "ROLE_GERENTE", "ROLE_ADMINISTRACION")) {
            loguearComo(rol);
            assertDoesNotThrow(() -> llamada.accept(gestion), rol);
        }
    }

    @ParameterizedTest(name = "{0} con el resto de los roles: 403")
    @MethodSource("endpointsDeGestion")
    void elRestoNoPuedeRevisar(String endpoint, Consumer<SolicitudClienteController> llamada) {
        for (String rol : List.of("ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO",
                "ROLE_CARPERO", "ROLE_EMPLEADO", "ROLE_CLIENTE")) {
            loguearComo(rol);
            assertThrows(AccessDeniedException.class, () -> llamada.accept(gestion), rol);
        }
        verifyNoInteractions(servicio);
    }

    @ParameterizedTest(name = "{0} sin sesión: rechazado")
    @MethodSource("endpointsDeGestion")
    void sinSesionNoSePuedeRevisar(String endpoint, Consumer<SolicitudClienteController> llamada) {
        assertThrows(RuntimeException.class, () -> llamada.accept(gestion));
        verifyNoInteractions(servicio);
    }

    @Test
    void elPedidoDeReactivacionEsPublico() {
        ResponseEntity<MensajeDTO> respuesta = publico.solicitar(pedido("mgomez"), desde("10.0.0.1"));

        assertEquals(HttpStatus.CREATED, respuesta.getStatusCode());
        assertEquals(SolicitudReactivacionController.MENSAJE_SOLICITUD_ENVIADA, respuesta.getBody().mensaje());
        verify(servicio).solicitarReactivacion("mgomez", "Segura2026!", "Quiero volver");
    }

    @Test
    void elLimitePorUsuarioCortaAntesDeVerificarLasCredenciales() {
        for (int i = 1; i <= 3; i++) publico.solicitar(pedido("mgomez"), desde("10.0.1." + i));

        assertThrows(DemasiadasSolicitudesException.class, () -> publico.solicitar(pedido("mgomez"), desde("10.0.1.9")));
        verify(servicio, times(3)).solicitarReactivacion(anyString(), anyString(), any());
    }

    @Test
    void elLimitePorIpCortaAunqueCambieElUsuario() {
        for (int i = 1; i <= 5; i++) publico.solicitar(pedido("u" + i), desde("10.0.2.1"));

        assertThrows(DemasiadasSolicitudesException.class, () -> publico.solicitar(pedido("u6"), desde("10.0.2.1")));
        verify(servicio, times(5)).solicitarReactivacion(anyString(), anyString(), any());
    }

    private static SolicitudReactivacionDTO pedido(String usuario) {
        return new SolicitudReactivacionDTO(usuario, "Segura2026!", "Quiero volver");
    }

    private static MockHttpServletRequest desde(String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/reactivacion");
        request.setRemoteAddr(ip);
        return request;
    }
}
