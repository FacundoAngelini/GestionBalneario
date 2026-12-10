package com.Gestion.MiBalnearioGestion.Common.MercadoPago;

import com.Gestion.MiBalnearioGestion.Common.MercadoPago.WebhookFirmaValidador.Resultado;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Firma del webhook de Mercado Pago: HMAC-SHA256 (hex) de {@code id:<data.id>;request-id:<x-request-id>;ts:<ts>;}
 * con la clave secreta de la aplicación. Las firmas esperadas se calculan acá con la misma receta del SDK oficial.
 */
class WebhookFirmaValidadorTest {

    private static final String CLAVE = "clave-secreta-de-prueba";
    private static final long AHORA = 1_765_000_000L; // segundos
    private static final String DATA_ID = "123456789";
    private static final String REQUEST_ID = "bb56a2f1-6aae-46ac-982e-9dcd3581d08e";

    private final Clock reloj = Clock.fixed(Instant.ofEpochSecond(AHORA), ZoneOffset.UTC);
    private final WebhookFirmaValidador validador = new WebhookFirmaValidador(reloj, CLAVE, true);

    private static String hmac(String clave, String manifiesto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(clave.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8)));
    }

    private static String encabezado(String ts, String dataId, String requestId) throws Exception {
        return "ts=" + ts + ",v1=" + hmac(CLAVE, WebhookFirmaValidador.manifiesto(dataId, requestId, ts));
    }

    @Test
    void elManifiestoSigueLaRecetaDeMercadoPago() {
        assertEquals("id:123;request-id:abc;ts:1700;", WebhookFirmaValidador.manifiesto("123", "abc", "1700"));
        assertEquals("request-id:abc;ts:1700;", WebhookFirmaValidador.manifiesto(null, "abc", "1700"));
        assertEquals("id:123;ts:1700;", WebhookFirmaValidador.manifiesto("123", " ", "1700"));
    }

    @Test
    void firmaValidaConTsEnSegundos() throws Exception {
        String ts = String.valueOf(AHORA);
        assertEquals(Resultado.VALIDA, validador.validar(encabezado(ts, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
    }

    @Test
    void firmaValidaConTsEnMilisegundos() throws Exception {
        String ts = String.valueOf(AHORA * 1000);
        assertEquals(Resultado.VALIDA, validador.validar(encabezado(ts, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
    }

    @Test
    void aceptaEspaciosYV1EnMayusculas() throws Exception {
        String ts = String.valueOf(AHORA);
        String v1 = hmac(CLAVE, WebhookFirmaValidador.manifiesto(DATA_ID, REQUEST_ID, ts)).toUpperCase();
        assertEquals(Resultado.VALIDA, validador.validar(" ts=" + ts + " , v1=" + v1, REQUEST_ID, DATA_ID));
    }

    @Test
    void sinRequestIdSeFirmaSinEsaParte() throws Exception {
        String ts = String.valueOf(AHORA);
        assertEquals(Resultado.VALIDA, validador.validar(encabezado(ts, DATA_ID, null), null, DATA_ID));
    }

    @Test
    void firmaConOtraClaveNoCoincide() throws Exception {
        String ts = String.valueOf(AHORA);
        String firma = "ts=" + ts + ",v1=" + hmac("otra-clave", WebhookFirmaValidador.manifiesto(DATA_ID, REQUEST_ID, ts));
        assertEquals(Resultado.NO_COINCIDE, validador.validar(firma, REQUEST_ID, DATA_ID));
    }

    @Test
    void otroDataIdNoCoincide() throws Exception {
        String ts = String.valueOf(AHORA);
        assertEquals(Resultado.NO_COINCIDE, validador.validar(encabezado(ts, DATA_ID, REQUEST_ID), REQUEST_ID, "999"));
    }

    @Test
    void otroRequestIdNoCoincide() throws Exception {
        String ts = String.valueOf(AHORA);
        assertEquals(Resultado.NO_COINCIDE, validador.validar(encabezado(ts, DATA_ID, REQUEST_ID), "otro-request", DATA_ID));
    }

    @Test
    void cambiarElTsDelEncabezadoInvalidaLaFirma() throws Exception {
        String firma = encabezado(String.valueOf(AHORA), DATA_ID, REQUEST_ID).replace("ts=" + AHORA, "ts=" + (AHORA - 10));
        assertEquals(Resultado.NO_COINCIDE, validador.validar(firma, REQUEST_ID, DATA_ID));
    }

    @Test
    void sinEncabezadoSeRechaza() {
        assertEquals(Resultado.SIN_FIRMA, validador.validar(null, REQUEST_ID, DATA_ID));
        assertEquals(Resultado.SIN_FIRMA, validador.validar("  ", REQUEST_ID, DATA_ID));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "v1=abcdef",                 // sin ts
            "ts=1765000000",             // sin v1
            "ts=,v1=abcdef",             // ts vacío
            "ts=ayer,v1=abcdef",         // ts no numérico
            "ts=1765000000,v1=zz-no-hex", // v1 no es hex
            "ts=1765000000,v1=abc",      // hex de largo impar
            "cualquier cosa"
    })
    void formatoInvalidoSeRechaza(String encabezado) {
        assertEquals(Resultado.FORMATO_INVALIDO, validador.validar(encabezado, REQUEST_ID, DATA_ID));
    }

    @Test
    void fueraDeLaToleranciaSeRechazaAunqueLaFirmaSeaCorrecta() throws Exception {
        long tolerancia = WebhookFirmaValidador.TOLERANCIA.toSeconds();
        String viejo = String.valueOf(AHORA - tolerancia - 1);
        String futuro = String.valueOf(AHORA + tolerancia + 1);
        assertEquals(Resultado.FUERA_DE_TIEMPO, validador.validar(encabezado(viejo, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
        assertEquals(Resultado.FUERA_DE_TIEMPO, validador.validar(encabezado(futuro, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
    }

    @Test
    void justoEnElBordeDeLaToleranciaSeAcepta() throws Exception {
        long tolerancia = WebhookFirmaValidador.TOLERANCIA.toSeconds();
        String borde = String.valueOf(AHORA - tolerancia);
        assertEquals(Resultado.VALIDA, validador.validar(encabezado(borde, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
    }

    @Test
    void sinClaveSeRechazaTodo() throws Exception {
        WebhookFirmaValidador sinClave = new WebhookFirmaValidador(reloj, "  ", true);
        String ts = String.valueOf(AHORA);
        assertEquals(Resultado.SIN_CLAVE, sinClave.validar(encabezado(ts, DATA_ID, REQUEST_ID), REQUEST_ID, DATA_ID));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "true", "TRUE", "cualquiera"})
    void soloFalseDesactivaLaValidacion(String valor) {
        assertTrue(new WebhookFirmaValidador(CLAVE, valor).activa());
        assertFalse(new WebhookFirmaValidador(CLAVE, "false").activa());
        assertFalse(new WebhookFirmaValidador(CLAVE, " False ").activa());
    }
}
