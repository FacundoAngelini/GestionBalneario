package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoADevolverService;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Pagos a devolver (C.6): listar y registrar la devolución es solo de ADMIN y GERENTE.
 * /pagos/** es permitAll en SecurityConfig, así que la única barrera es el @PreAuthorize.
 * Contexto mínimo, sin base ni filtro JWT; sin rol suficiente Spring lanza AccessDeniedException (403).
 */
@SpringJUnitConfig(PagoADevolverControllerSeguridadTest.Config.class)
class PagoADevolverControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean PagoADevolverService pagoADevolverService() { return mock(PagoADevolverService.class); }
        @Bean PagoADevolverController pagoADevolverController(PagoADevolverService s) {
            return new PagoADevolverController(s);
        }
    }

    @Autowired private PagoADevolverController controller;
    @Autowired private PagoADevolverService servicio;

    private static final UUID ID = UUID.randomUUID();
    private final RegistrarDevolucionDTO devolucion =
            new RegistrarDevolucionDTO(LocalDate.now(), BigDecimal.TEN, "Devuelto desde el panel");

    @BeforeEach
    void limpiarFalsos() {
        reset(servicio);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0} lista y registra devoluciones")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE"})
    void adminYGerentePuedenListarYRegistrar(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.listar(EEstadoDevolucion.PENDIENTE));
        assertDoesNotThrow(() -> controller.registrarDevolucion(ID, devolucion));
        verify(servicio).listar(EEstadoDevolucion.PENDIENTE);
        verify(servicio).registrarDevolucion(ID, devolucion);
    }

    @ParameterizedTest(name = "{0} no puede ver ni registrar devoluciones")
    @ValueSource(strings = {"ROLE_ADMINISTRACION", "ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR",
            "ROLE_COCINERO", "ROLE_CARPERO", "ROLE_CLIENTE"})
    void elRestoDeLosRolesRecibe403(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.listar(EEstadoDevolucion.PENDIENTE));
        assertThrows(AccessDeniedException.class, () -> controller.registrarDevolucion(ID, devolucion));
        verifyNoInteractions(servicio);
    }

    @Test
    void elClienteVeSusDevoluciones() {
        loguearComo("ROLE_CLIENTE");
        assertDoesNotThrow(() -> controller.mios());
        verify(servicio).listarDelCliente();
    }

    @ParameterizedTest(name = "{0} no usa el listado del cliente")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_ADMINISTRACION", "ROLE_CAJERO", "ROLE_MOZO",
            "ROLE_REPARTIDOR", "ROLE_COCINERO", "ROLE_CARPERO"})
    void elPersonalNoUsaElListadoDelCliente(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.mios());
        verifyNoInteractions(servicio);
    }

    @Test
    void sinSesionNoPasa() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> controller.mios());
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> controller.listar(EEstadoDevolucion.PENDIENTE));
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> controller.registrarDevolucion(ID, devolucion));
        verifyNoInteractions(servicio);
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
