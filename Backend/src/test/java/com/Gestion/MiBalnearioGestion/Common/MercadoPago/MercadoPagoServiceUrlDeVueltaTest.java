package com.Gestion.MiBalnearioGestion.Common.MercadoPago;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MercadoPagoServiceUrlDeVueltaTest {

    private static final UUID ID = UUID.fromString("7a8b9c0d-1e2f-4a4b-8c6d-e5f6d7c8b9a0");

    @Test
    void reservaLlevaTipoEIdEnLaUrlDeVuelta() {
        String url = MercadoPagoService.urlDeVuelta("http://localhost:4200/pago-exitoso",
                MercadoPagoService.OperacionPago.RESERVA, ID);

        assertEquals("http://localhost:4200/pago-exitoso?tipo=reserva&id=" + ID, url);
    }

    @Test
    void pedidoLlevaTipoEIdEnLaUrlDeVuelta() {
        String url = MercadoPagoService.urlDeVuelta("https://arena.example/pago-pendiente",
                MercadoPagoService.OperacionPago.PEDIDO, ID);

        assertEquals("https://arena.example/pago-pendiente?tipo=pedido&id=" + ID, url);
    }
}
