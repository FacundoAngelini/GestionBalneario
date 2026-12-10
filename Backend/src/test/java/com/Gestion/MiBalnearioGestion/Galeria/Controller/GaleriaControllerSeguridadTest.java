package com.Gestion.MiBalnearioGestion.Galeria.Controller;

import com.Gestion.MiBalnearioGestion.Galeria.Service.IGaleriaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Los @PreAuthorize de GaleriaController (tabla de docs/roles-y-permisos.md).
 *
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT: el controller, la seguridad por método
 * y un servicio falso. Si el rol no alcanza, Spring lanza AccessDeniedException (403 en la API).
 * La regla de SecurityConfig (solo el GET es público) no se prueba acá: necesita la aplicación entera.
 */
@SpringJUnitConfig(GaleriaControllerSeguridadTest.Config.class)
class GaleriaControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IGaleriaService galeriaService() { return mock(IGaleriaService.class); }
        @Bean GaleriaController galeriaController(IGaleriaService s) { return new GaleriaController(s); }
    }

    @Autowired private GaleriaController controller;
    @Autowired private IGaleriaService galeriaService;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void limpiarFalso() {
        reset(galeriaService);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", null, List.of(new SimpleGrantedAuthority(rol))));
    }

    /** Endpoints que modifican la galería: solo ADMIN y GERENTE. */
    static Stream<Arguments> endpointsDeGestion() {
        return Stream.of(
                Arguments.of("POST /galeria", (Consumer<GaleriaController>) c -> c.subir(null, null)),
                Arguments.of("DELETE /galeria/{id}", (Consumer<GaleriaController>) c -> c.quitar(ID)),
                Arguments.of("PATCH /galeria/{id}/portada", (Consumer<GaleriaController>) c -> c.marcarPortada(ID)));
    }

    @Test
    void elListadoEsPublico() {
        // Sin usuario logueado
        assertDoesNotThrow(() -> controller.listar());
        verify(galeriaService).listar();
    }

    @ParameterizedTest(name = "listado con {0}: permitido")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_CLIENTE", "ROLE_MOZO"})
    void elListadoTambienSirveConSesion(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.listar());
    }

    @ParameterizedTest(name = "{0} con ADMIN y GERENTE: permitido")
    @MethodSource("endpointsDeGestion")
    void adminYGerentePuedenGestionarLaGaleria(String endpoint, Consumer<GaleriaController> llamada) {
        for (String rol : List.of("ROLE_ADMIN", "ROLE_GERENTE")) {
            loguearComo(rol);
            assertDoesNotThrow(() -> llamada.accept(controller), rol);
        }
    }

    @ParameterizedTest(name = "{0} con el resto de los roles: 403")
    @MethodSource("endpointsDeGestion")
    void elRestoNoPuedeGestionarLaGaleria(String endpoint, Consumer<GaleriaController> llamada) {
        for (String rol : List.of("ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO",
                "ROLE_ADMINISTRACION", "ROLE_CARPERO", "ROLE_EMPLEADO", "ROLE_CLIENTE")) {
            loguearComo(rol);
            assertThrows(AccessDeniedException.class, () -> llamada.accept(controller), rol);
        }
        verifyNoInteractions(galeriaService);
    }

    @ParameterizedTest(name = "{0} sin sesión: rechazado")
    @MethodSource("endpointsDeGestion")
    void sinSesionNoSePuedeGestionarLaGaleria(String endpoint, Consumer<GaleriaController> llamada) {
        // Sin usuario: Spring lanza un error de autenticación o acceso (401 o 403 en la API)
        assertThrows(RuntimeException.class, () -> llamada.accept(controller));
        verifyNoInteractions(galeriaService);
    }
}
