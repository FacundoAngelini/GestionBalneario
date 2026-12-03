package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ConfiguracionPagoDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.ConfiguracionPagoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * El descuento por efectivo lo define solo el admin (PUT /configuracion/pagos, rol ADMIN).
 *
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT: el controller, la seguridad por método
 * y un servicio falso. Si el rol no alcanza, Spring lanza AccessDeniedException (403 en la API).
 */
@SpringJUnitConfig(ConfiguracionPagoControllerSeguridadTest.Config.class)
class ConfiguracionPagoControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean ConfiguracionPagoService configuracionPagoService() { return mock(ConfiguracionPagoService.class); }
        @Bean ConfiguracionPagoController configuracionPagoController(ConfiguracionPagoService s) {
            return new ConfiguracionPagoController(s);
        }
    }

    @Autowired private ConfiguracionPagoController controller;
    @Autowired private ConfiguracionPagoService servicio;

    private final ConfiguracionPagoDTO quinceDescuento = new ConfiguracionPagoDTO(15.0);

    @BeforeEach
    void limpiarFalsos() {
        reset(servicio);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void soloElAdminPuedeCambiarElDescuentoPorEfectivo() {
        // Prepara: usuario ADMIN
        loguearComo("ROLE_ADMIN");
        // Ejecuta: cambia el descuento al 15 %, sin "acceso denegado"
        assertDoesNotThrow(() -> controller.actualizar(quinceDescuento));
        // Verifica: pasó la seguridad y llegó al servicio con ese valor
        verify(servicio).actualizarDescuentoEfectivo(15.0);
    }

    @ParameterizedTest(name = "{0} no puede cambiar el descuento")
    @ValueSource(strings = {"ROLE_GERENTE", "ROLE_ADMINISTRACION", "ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_CLIENTE"})
    void gerenteAdministracionYQuienCobraNoPuedenCambiarElDescuento(String rol) {
        // Prepara: cada uno de los 6 roles (6 corridas), incluidos todos los que cobran
        loguearComo(rol);
        // Ejecuta y verifica: cambiar el descuento lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> controller.actualizar(quinceDescuento));
        // Verifica: el descuento no se tocó
        verifyNoInteractions(servicio);
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
