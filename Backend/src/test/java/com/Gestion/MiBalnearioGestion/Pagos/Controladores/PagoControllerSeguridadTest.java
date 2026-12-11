package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoConsultaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Listado y detalle de pagos (C.7): ADMIN, GERENTE, ADMINISTRACION y CAJERO. El alcance por tipo de pago
 * (reservas o pedidos) se prueba en PagoConsultaServiceTest. /pagos/** es permitAll: la barrera es el @PreAuthorize.
 */
@SpringJUnitConfig(PagoControllerSeguridadTest.Config.class)
class PagoControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IPagoService pagoService() { return mock(IPagoService.class); }
        @Bean PagoConsultaService pagoConsultaService() { return mock(PagoConsultaService.class); }
        @Bean PagoController pagoController(IPagoService s, PagoConsultaService c) {
            return new PagoController(s, c);
        }
    }

    @Autowired private PagoController controller;
    @Autowired private PagoConsultaService consulta;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void limpiarFalsos() {
        reset(consulta);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0} lista pagos y ve el detalle")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_ADMINISTRACION", "ROLE_CAJERO"})
    void losRolesConAccesoListanYVenElDetalle(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> listar());
        assertDoesNotThrow(() -> controller.detalle(ID));
        verify(consulta).listar(null, null, null, null, null, null, null, null, null);
        verify(consulta).detalle(ID);
    }

    @ParameterizedTest(name = "{0} no puede ver los pagos")
    @ValueSource(strings = {"ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO", "ROLE_CARPERO", "ROLE_CLIENTE"})
    void elRestoDeLosRolesRecibe403(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, this::listar);
        assertThrows(AccessDeniedException.class, () -> controller.detalle(ID));
        verifyNoInteractions(consulta);
    }

    @ParameterizedTest(name = "{0} ve el cierre del día")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_CAJERO"})
    void cajeroGerenteYAdminVenElCierre(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.cierreDelDia(null));
        verify(consulta).cierreDelDia(null);
    }

    @ParameterizedTest(name = "{0} no ve el cierre del día")
    @ValueSource(strings = {"ROLE_ADMINISTRACION", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO", "ROLE_CARPERO", "ROLE_CLIENTE"})
    void elRestoNoVeElCierre(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.cierreDelDia(null));
        verifyNoInteractions(consulta);
    }

    @Test
    void sinSesionNoPasa() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, this::listar);
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> controller.detalle(ID));
        verifyNoInteractions(consulta);
    }

    private void listar() {
        controller.listarPagosFiltrados(null, null, null, null, null, null, null, null, null);
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
