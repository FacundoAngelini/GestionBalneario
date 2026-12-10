package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Common.MercadoPago.WebhookFirmaValidador;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.WebhookFirmaValidador.Resultado;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Webhook de Mercado Pago: los avisos de pago deben venir firmados; lo que no es "payment" se ignora sin validar.
 * El validador está simulado (su lógica se prueba en WebhookFirmaValidadorTest).
 */
@ExtendWith(OutputCaptureExtension.class)
class WebhookControllerTest {

    private static final String URL = "/api/v1/public/webhooks/mercadopago";
    private static final String FIRMA = "ts=1765000000,v1=abcdef";
    private static final String REQUEST_ID = "req-1";

    private PagoService pagoService;
    private WebhookFirmaValidador validador;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        pagoService = mock(PagoService.class);
        validador = mock(WebhookFirmaValidador.class);
        when(validador.activa()).thenReturn(true);
        mvc = MockMvcBuilders.standaloneSetup(new WebhookController(pagoService, validador)).build();
    }

    private static String cuerpoPago(String id) {
        return "{\"action\":\"payment.updated\",\"type\":\"payment\",\"data\":{\"id\":\"" + id + "\"}}";
    }

    @Test
    void pagoFirmadoSeProcesaConElDataIdDeLaUrl() throws Exception {
        when(validador.validar(FIRMA, REQUEST_ID, "123")).thenReturn(Resultado.VALIDA);

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA).header("x-request-id", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isOk());

        verify(pagoService).procesarNotificacionPago("123");
    }

    @Test
    void pagoConFirmaInvalidaDa401YNoSeProcesa() throws Exception {
        when(validador.validar(any(), any(), any())).thenReturn(Resultado.NO_COINCIDE);

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA).header("x-request-id", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void pagoSinFirmaDa401YNoSeProcesa() throws Exception {
        when(validador.validar(isNull(), any(), any())).thenReturn(Resultado.SIN_FIRMA);

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void sinClaveConfiguradaDa401() throws Exception {
        when(validador.validar(any(), any(), any())).thenReturn(Resultado.SIN_CLAVE);

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void dataIdDelBodyDistintoAlDeLaUrlDa401() throws Exception {
        when(validador.validar(any(), any(), any())).thenReturn(Resultado.VALIDA);

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA).header("x-request-id", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("999")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void pagoSinDataIdEnLaUrlDa401() throws Exception {
        mvc.perform(post(URL).header("x-signature", FIRMA)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void ipnDePagoSinFirmaDa401() throws Exception {
        mvc.perform(post(URL).param("topic", "payment").param("id", "123"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(pagoService);
    }

    @Test
    void merchantOrderSeIgnoraSinValidarNiProcesar() throws Exception {
        mvc.perform(post(URL).param("topic", "merchant_order").param("id", "555"))
                .andExpect(status().isOk());
        mvc.perform(post(URL).param("data.id", "555").param("type", "merchant_order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"merchant_order\",\"data\":{\"id\":\"555\"}}"))
                .andExpect(status().isOk());

        verify(validador, never()).validar(any(), any(), any());
        verifyNoInteractions(pagoService);
    }

    @Test
    void conLaValidacionDesactivadaSeProcesaSinFirma() throws Exception {
        when(validador.activa()).thenReturn(false);

        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isOk());

        verify(validador, never()).validar(any(), any(), any());
        verify(pagoService).procesarNotificacionPago("123");
    }

    @Test
    void elLogNoTraeElBodyDelAviso(CapturedOutput salida) throws Exception {
        when(validador.validar(FIRMA, REQUEST_ID, "123")).thenReturn(Resultado.VALIDA);
        String cuerpo = "{\"action\":\"payment.updated\",\"type\":\"payment\",\"user_id\":\"usuario-secreto-99\",\"data\":{\"id\":\"123\"}}";

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA).header("x-request-id", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk());

        assertTrue(salida.getAll().contains("Webhook MP recibido"));
        assertFalse(salida.getAll().contains("usuario-secreto-99"));
    }

    @Test
    void unErrorAlProcesarVaAlLogYRespondeIgual200(CapturedOutput salida) throws Exception {
        when(validador.validar(FIRMA, REQUEST_ID, "123")).thenReturn(Resultado.VALIDA);
        doThrow(new IllegalStateException("falla simulada")).when(pagoService).procesarNotificacionPago("123");

        mvc.perform(post(URL).param("data.id", "123").param("type", "payment")
                        .header("x-signature", FIRMA).header("x-request-id", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpoPago("123")))
                .andExpect(status().isOk());

        assertTrue(salida.getAll().contains("Error procesando la notificación del pago 123"));
    }
}
