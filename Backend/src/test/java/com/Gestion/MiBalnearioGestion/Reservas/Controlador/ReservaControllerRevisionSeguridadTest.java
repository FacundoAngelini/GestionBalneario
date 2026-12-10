package com.Gestion.MiBalnearioGestion.Reservas.Controlador;

import com.Gestion.MiBalnearioGestion.Reservas.DTO.ResolverRevisionDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * PUT /reservas/{id}/revision/resolver: solo admin, gerente y administración (403 para el resto).
 * Contexto de Spring mínimo, sin base de datos ni filtro JWT.
 */
@SpringJUnitConfig(ReservaControllerRevisionSeguridadTest.Config.class)
class ReservaControllerRevisionSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean IReservaServicio reservaServicio() { return mock(IReservaServicio.class); }
        @Bean ReservaController reservaController(IReservaServicio s) { return new ReservaController(s); }
    }

    @Autowired private ReservaController controller;
    @Autowired private IReservaServicio servicio;

    private final UUID id = UUID.randomUUID();
    private final ResolverRevisionDTO body = new ResolverRevisionDTO("Se devolvió el pago");

    @BeforeEach
    void limpiarFalsos() {
        reset(servicio);
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0} puede resolver un aviso")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE", "ROLE_ADMINISTRACION"})
    void elPersonalAdministrativoPuedeResolver(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> controller.resolverRevision(id, body));
        verify(servicio).resolverRevision(eq(id), eq("Se devolvió el pago"));
    }

    @ParameterizedTest(name = "{0} no puede resolver un aviso")
    @ValueSource(strings = {"ROLE_CLIENTE", "ROLE_CARPERO", "ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR"})
    void elRestoNoPuedeResolver(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> controller.resolverRevision(id, body));
        verifyNoInteractions(servicio);
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null, List.of(new SimpleGrantedAuthority(rol))));
    }
}
