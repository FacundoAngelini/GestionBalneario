package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Alcance del listado de pagos por rol (C.7). */
class AlcancePagosTest {

    private final AlcancePagos alcance = new AlcancePagos();

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest(name = "{0} ve todos los pagos y los datos de contacto")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE"})
    void adminYGerenteVenTodo(String rol) {
        loguearComo(rol);
        assertEquals(EnumSet.allOf(ETipoPago.class), alcance.tiposPermitidos());
        assertTrue(alcance.veDatosDeContacto());
    }

    @Test
    void administracionVeSoloReservas() {
        loguearComo("ROLE_ADMINISTRACION");
        assertEquals(Set.of(ETipoPago.RESERVA), alcance.tiposPermitidos());
        assertFalse(alcance.veDatosDeContacto());
    }

    @Test
    void cajeroVeSoloPedidos() {
        loguearComo("ROLE_CAJERO");
        assertEquals(Set.of(ETipoPago.PEDIDO), alcance.tiposPermitidos());
        assertFalse(alcance.veDatosDeContacto());
    }

    @Test
    void otroRolOSinSesionNoVeNada() {
        assertTrue(alcance.tiposPermitidos().isEmpty());
        loguearComo("ROLE_MOZO");
        assertTrue(alcance.tiposPermitidos().isEmpty());
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }
}
