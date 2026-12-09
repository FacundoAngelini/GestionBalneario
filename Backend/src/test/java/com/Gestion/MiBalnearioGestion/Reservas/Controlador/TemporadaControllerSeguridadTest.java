package com.Gestion.MiBalnearioGestion.Reservas.Controlador;

import com.Gestion.MiBalnearioGestion.Recursos.Entity.TemporadaValidator;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ConfiguracionTemporadaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ITemporadaServicio;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * La temporada la cambia solo el admin (PUT /temporada, rol ADMIN).
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT: el controller, la seguridad por método
 * y servicios falsos. Si el rol no alcanza, Spring lanza AccessDeniedException (403 en la API).
 */
@SpringJUnitConfig(TemporadaControllerSeguridadTest.Config.class)
class TemporadaControllerSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean TemporadaValidator temporadaValidator() { return mock(TemporadaValidator.class); }
        @Bean ITemporadaServicio temporadaServicio() { return mock(ITemporadaServicio.class); }
        @Bean TemporadaController temporadaController(TemporadaValidator v, ITemporadaServicio s) {
            return new TemporadaController(v, s);
        }
    }

    @Autowired private TemporadaController controller;
    @Autowired private ITemporadaServicio servicio;

    private static final LocalDate INICIO = LocalDate.of(2027, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2028, 3, 31);
    private final TemporadaController.TemporadaDTO dto = new TemporadaController.TemporadaDTO(INICIO, FIN);

    @BeforeEach
    void limpiarFalsos() {
        reset(servicio);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void elAdminPuedeCambiarLaTemporada() {
        loguearComo("ROLE_ADMIN");
        when(servicio.guardar(INICIO, FIN)).thenReturn(ConfiguracionTemporadaEntity.builder()
                .inicioTemporada(INICIO).fin_temporada(FIN).build());

        assertDoesNotThrow(() -> controller.guardar(dto));
        verify(servicio).guardar(INICIO, FIN);
    }

    @ParameterizedTest(name = "{0} no puede cambiar la temporada")
    @ValueSource(strings = {"ROLE_GERENTE", "ROLE_ADMINISTRACION", "ROLE_CAJERO", "ROLE_CARPERO", "ROLE_CLIENTE"})
    void nadieMasQueElAdminPuedeCambiarLaTemporada(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.guardar(dto));
        verifyNoInteractions(servicio);
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
