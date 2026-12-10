package com.Gestion.MiBalnearioGestion.Common.MercadoPago;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.AvisoPagoNoProcesableException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.MercadoPagoException;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.exceptions.MPApiException;
import com.mercadopago.exceptions.MPException;
import com.mercadopago.net.MPResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Qué errores de la consulta de un pago se reintentan y cuáles no. El cliente del SDK está simulado:
 * ningún test llama a Mercado Pago.
 */
class MercadoPagoServiceConsultarPagoTest {

    private final MercadoPagoService servicio = new MercadoPagoService();

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "12a", "99999999999999999999999"})
    void unIdNoNumericoNoSePuedeProcesarYNoSeConsulta(String id) {
        try (MockedConstruction<PaymentClient> cliente = mockConstruction(PaymentClient.class)) {
            assertThrows(AvisoPagoNoProcesableException.class, () -> servicio.consultarPago(id));
            assertTrue(cliente.constructed().isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 429, 500, 503})
    void todoErrorDeLaApiEsTransitorio(int codigo) {
        MercadoPagoException error = errorAlConsultar(
                new MPApiException("Api error", new MPResponse(codigo, Map.of(), "cuerpo-de-la-respuesta")));

        assertFalse(error instanceof AvisoPagoNoProcesableException);
        assertTrue(error.getMessage().contains("123"));
        assertTrue(error.getMessage().contains(String.valueOf(codigo)));
        assertFalse(error.getMessage().contains("cuerpo-de-la-respuesta"));
    }

    @Test
    void unaFallaDeComunicacionEsTransitoria() {
        MercadoPagoException error = errorAlConsultar(new MPException("tiempo agotado"));

        assertFalse(error instanceof AvisoPagoNoProcesableException);
        assertTrue(error.getMessage().contains("falla de comunicación: tiempo agotado"));
    }

    private MercadoPagoException errorAlConsultar(Exception falla) {
        try (MockedConstruction<PaymentClient> cliente = mockConstruction(PaymentClient.class,
                (mock, contexto) -> when(mock.get(anyLong())).thenThrow(falla))) {
            return assertThrows(MercadoPagoException.class, () -> servicio.consultarPago("123"));
        }
    }
}
