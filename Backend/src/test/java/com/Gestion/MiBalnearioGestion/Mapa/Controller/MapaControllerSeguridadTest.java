package com.Gestion.MiBalnearioGestion.Mapa.Controller;

import com.Gestion.MiBalnearioGestion.Mapa.DTO.MapaBalnearioDTO;
import com.Gestion.MiBalnearioGestion.Mapa.Service.IMapaService;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Los @PreAuthorize de MapaController (tabla de docs/roles-y-permisos.md) y la respuesta sin mapa.
 *
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT. La regla de SecurityConfig
 * (solo el GET es público) no se prueba acá: necesita la aplicación entera.
 */
@SpringJUnitConfig(MapaControllerSeguridadTest.Config.class)
class MapaControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IMapaService mapaService() { return mock(IMapaService.class); }
        @Bean MapaController mapaController(IMapaService s) { return new MapaController(s); }
    }

    @Autowired private MapaController controller;
    @Autowired private IMapaService mapaService;

    @BeforeEach
    void limpiarFalso() {
        reset(mapaService);
        when(mapaService.obtener()).thenReturn(Optional.empty());
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", null, List.of(new SimpleGrantedAuthority(rol))));
    }

    /** Endpoints que modifican el mapa: solo ADMIN y GERENTE. */
    static Stream<Arguments> endpointsDeGestion() {
        return Stream.of(
                Arguments.of("PUT /mapa", (Consumer<MapaController>) c -> c.reemplazar(null, null)),
                Arguments.of("DELETE /mapa", (Consumer<MapaController>) MapaController::quitar));
    }

    @Test
    void laLecturaEsPublica() {
        // Sin usuario logueado
        assertDoesNotThrow(() -> controller.obtener());
        verify(mapaService).obtener();
    }

    @ParameterizedTest(name = "lectura con {0}: permitida")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_CLIENTE", "ROLE_CAJERO"})
    void laLecturaTambienSirveConSesion(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.obtener());
    }

    @Test
    void sinMapaResponde204() {
        assertEquals(HttpStatus.NO_CONTENT, controller.obtener().getStatusCode());
    }

    @Test
    void conMapaResponde200ConElMapa() {
        MapaBalnearioDTO mapa = new MapaBalnearioDTO("https://img/mapa.jpg", null, LocalDateTime.now());
        when(mapaService.obtener()).thenReturn(Optional.of(mapa));

        var respuesta = controller.obtener();

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals(mapa, respuesta.getBody());
    }

    @ParameterizedTest(name = "{0} con ADMIN y GERENTE: permitido")
    @MethodSource("endpointsDeGestion")
    void adminYGerentePuedenGestionarElMapa(String endpoint, Consumer<MapaController> llamada) {
        for (String rol : List.of("ROLE_ADMIN", "ROLE_GERENTE")) {
            loguearComo(rol);
            assertDoesNotThrow(() -> llamada.accept(controller), rol);
        }
    }

    @ParameterizedTest(name = "{0} con el resto de los roles: 403")
    @MethodSource("endpointsDeGestion")
    void elRestoNoPuedeGestionarElMapa(String endpoint, Consumer<MapaController> llamada) {
        for (String rol : List.of("ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO",
                "ROLE_ADMINISTRACION", "ROLE_CARPERO", "ROLE_EMPLEADO", "ROLE_CLIENTE")) {
            loguearComo(rol);
            assertThrows(AccessDeniedException.class, () -> llamada.accept(controller), rol);
        }
        verify(mapaService, never()).reemplazar(any(), any());
        verify(mapaService, never()).quitar();
    }

    @ParameterizedTest(name = "{0} sin sesión: rechazado")
    @MethodSource("endpointsDeGestion")
    void sinSesionNoSePuedeGestionarElMapa(String endpoint, Consumer<MapaController> llamada) {
        assertThrows(RuntimeException.class, () -> llamada.accept(controller));
        verify(mapaService, never()).reemplazar(any(), any());
        verify(mapaService, never()).quitar();
    }
}
