package com.Gestion.MiBalnearioGestion.Productos.Controller;

import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Service.IProductoService;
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
 * Los @PreAuthorize de ProductoController (tabla de docs/roles-y-permisos.md).
 *
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT: el controller, la seguridad por método
 * y un servicio falso. Si el rol no alcanza, Spring lanza AccessDeniedException (403 en la API).
 */
@SpringJUnitConfig(ProductoControllerSeguridadTest.Config.class)
class ProductoControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IProductoService productoService() { return mock(IProductoService.class); }
        @Bean ProductoController productoController(IProductoService s) { return new ProductoController(s); }
    }

    @Autowired private ProductoController controller;
    @Autowired private IProductoService productoService;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void limpiarFalso() {
        reset(productoService);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", null, List.of(new SimpleGrantedAuthority(rol))));
    }

    /** Endpoints que modifican productos: solo ADMIN y GERENTE. */
    static Stream<Arguments> endpointsDeGestion() {
        return Stream.of(
                Arguments.of("POST /productos", (Consumer<ProductoController>) c -> c.crear(new ProductoDTO())),
                Arguments.of("PUT /productos/{id}", (Consumer<ProductoController>) c -> c.actualizar(ID, new ProductoDTO())),
                Arguments.of("DELETE /productos/{id}", (Consumer<ProductoController>) c -> c.borrar(ID)),
                Arguments.of("PATCH /productos/{id}/reactivar", (Consumer<ProductoController>) c -> c.reactivar(ID)),
                Arguments.of("PUT /productos/{id}/foto", (Consumer<ProductoController>) c -> c.cambiarFoto(ID, null)),
                Arguments.of("DELETE /productos/{id}/foto", (Consumer<ProductoController>) c -> c.quitarFoto(ID)));
    }

    /** Endpoints de consulta del personal. */
    static Stream<Arguments> endpointsDeConsulta() {
        return Stream.of(
                Arguments.of("GET /productos", (Consumer<ProductoController>) c -> c.listarTodos(null, null, null)),
                Arguments.of("GET /productos/{id}", (Consumer<ProductoController>) c -> c.obtenerProducto(ID)));
    }

    @Test
    void elCatalogoDeDisponiblesEsPublico() {
        // Sin usuario logueado
        assertDoesNotThrow(() -> controller.listarDisponibles());
        verify(productoService).listarDisponibles();
    }

    @ParameterizedTest(name = "{0} con ADMIN y GERENTE: permitido")
    @MethodSource("endpointsDeGestion")
    void adminYGerentePuedenGestionarProductos(String endpoint, Consumer<ProductoController> llamada) {
        for (String rol : List.of("ROLE_ADMIN", "ROLE_GERENTE")) {
            loguearComo(rol);
            assertDoesNotThrow(() -> llamada.accept(controller), rol);
        }
    }

    @ParameterizedTest(name = "{0} con el resto de los roles: 403")
    @MethodSource("endpointsDeGestion")
    void elRestoNoPuedeGestionarProductos(String endpoint, Consumer<ProductoController> llamada) {
        for (String rol : List.of("ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO",
                "ROLE_ADMINISTRACION", "ROLE_CARPERO", "ROLE_CLIENTE")) {
            loguearComo(rol);
            assertThrows(AccessDeniedException.class, () -> llamada.accept(controller), rol);
        }
        verifyNoInteractions(productoService);
    }

    @ParameterizedTest(name = "{0} sin sesión: rechazado")
    @MethodSource("endpointsDeGestion")
    void sinSesionNoSePuedeGestionarProductos(String endpoint, Consumer<ProductoController> llamada) {
        // Sin usuario: Spring lanza un error de autenticación o acceso (401 o 403 en la API)
        assertThrows(RuntimeException.class, () -> llamada.accept(controller));
        verifyNoInteractions(productoService);
    }

    @ParameterizedTest(name = "consultas con {0}: permitido")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR"})
    void elPersonalPuedeConsultarProductos(String rol) {
        loguearComo(rol);
        endpointsDeConsulta().forEach(args ->
                assertDoesNotThrow(() -> ((Consumer<ProductoController>) args.get()[1]).accept(controller), (String) args.get()[0]));
    }

    @ParameterizedTest(name = "consultas con {0}: 403")
    @ValueSource(strings = {"ROLE_CLIENTE", "ROLE_COCINERO", "ROLE_ADMINISTRACION", "ROLE_CARPERO"})
    void elRestoNoPuedeConsultarTodosLosProductos(String rol) {
        loguearComo(rol);
        endpointsDeConsulta().forEach(args ->
                assertThrows(AccessDeniedException.class,
                        () -> ((Consumer<ProductoController>) args.get()[1]).accept(controller), (String) args.get()[0]));
        verifyNoInteractions(productoService);
    }
}
