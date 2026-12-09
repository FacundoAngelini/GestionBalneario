package com.Gestion.MiBalnearioGestion.Common.MercadoPago;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Valida la firma (encabezado x-signature) de los avisos del webhook de Mercado Pago.
 *
 * Mercado Pago firma con HMAC-SHA256 (hex) el manifiesto {@code id:<data.id>;request-id:<x-request-id>;ts:<ts>;}
 * usando la clave secreta de la aplicación (Tus integraciones → Webhooks). {@code data.id} es el parámetro de la
 * URL tal como llega; si falta el id o el request-id, esa parte no va en el manifiesto (igual que el SDK oficial).
 *
 * - Por omisión la validación está activa. Sin clave ({@code MP_WEBHOOK_SECRET}) se rechazan todos los avisos.
 * - Se desactiva solo a propósito con {@code MP_WEBHOOK_VALIDAR_FIRMA=false} (para probar a mano), con aviso en el log.
 * - La comparación es en tiempo constante y el {@code ts} admite una diferencia de {@link #TOLERANCIA}.
 *   El SDK toma {@code ts} en segundos, pero la documentación muestra ejemplos en milisegundos: se aceptan los dos.
 */
@Component
@Slf4j
public class WebhookFirmaValidador {

    static final Duration TOLERANCIA = Duration.ofMinutes(5);
    /** Un ts mayor que esto está en milisegundos (en segundos sería el año 33658). */
    private static final long LIMITE_SEGUNDOS = 1_000_000_000_000L;

    public enum Resultado { VALIDA, SIN_CLAVE, SIN_FIRMA, FORMATO_INVALIDO, FUERA_DE_TIEMPO, NO_COINCIDE }

    private final Clock reloj;
    private final String clave;
    private final boolean activa;

    @Autowired
    public WebhookFirmaValidador(@Value("${mp.webhook-secret:}") String clave,
                                 @Value("${mp.webhook-validar-firma:true}") String validarFirma) {
        // Solo "false" la desactiva: vacío o cualquier otro valor deja la validación activa.
        this(Clock.systemUTC(), clave, !"false".equalsIgnoreCase(validarFirma == null ? "" : validarFirma.trim()));
    }

    /** Para tests: permite un reloj falso. */
    WebhookFirmaValidador(Clock reloj, String clave, boolean activa) {
        this.reloj = reloj;
        this.clave = clave == null ? "" : clave.trim();
        this.activa = activa;
        if (!activa) {
            log.warn("ATENCIÓN: la firma del webhook de Mercado Pago NO se valida (MP_WEBHOOK_VALIDAR_FIRMA=false). "
                    + "Cualquiera puede enviar avisos de pago. Usarlo solo para pruebas locales.");
        } else if (this.clave.isEmpty()) {
            log.error("Falta MP_WEBHOOK_SECRET: el webhook de Mercado Pago va a rechazar todos los avisos de pago. "
                    + "Cargar la clave secreta de la aplicación (Tus integraciones → Webhooks).");
        }
    }

    /** false solo si se desactivó a propósito con MP_WEBHOOK_VALIDAR_FIRMA=false. */
    public boolean activa() {
        return activa;
    }

    public Resultado validar(String xSignature, String xRequestId, String dataId) {
        if (clave.isEmpty()) return Resultado.SIN_CLAVE;
        if (xSignature == null || xSignature.isBlank()) return Resultado.SIN_FIRMA;

        String ts = null;
        String v1 = null;
        for (String parte : xSignature.split(",")) {
            String[] claveValor = parte.trim().split("=", 2);
            if (claveValor.length != 2) continue;
            String nombre = claveValor[0].trim();
            String valor = claveValor[1].trim();
            if ("ts".equals(nombre)) ts = valor;
            else if ("v1".equals(nombre)) v1 = valor;
        }
        if (ts == null || ts.isEmpty() || v1 == null || v1.isEmpty()) return Resultado.FORMATO_INVALIDO;

        Instant momento;
        byte[] firmaRecibida;
        try {
            long numero = Long.parseLong(ts);
            momento = numero > LIMITE_SEGUNDOS ? Instant.ofEpochMilli(numero) : Instant.ofEpochSecond(numero);
            firmaRecibida = HexFormat.of().parseHex(v1);
        } catch (IllegalArgumentException | java.time.DateTimeException e) {
            return Resultado.FORMATO_INVALIDO;
        }

        Duration diferencia = Duration.between(momento, reloj.instant()).abs();
        if (diferencia.compareTo(TOLERANCIA) > 0) return Resultado.FUERA_DE_TIEMPO;

        byte[] firmaEsperada = hmac(manifiesto(dataId, xRequestId, ts));
        return MessageDigest.isEqual(firmaEsperada, firmaRecibida) ? Resultado.VALIDA : Resultado.NO_COINCIDE;
    }

    static String manifiesto(String dataId, String xRequestId, String ts) {
        StringBuilder sb = new StringBuilder();
        if (dataId != null && !dataId.isBlank()) sb.append("id:").append(dataId.trim()).append(';');
        if (xRequestId != null && !xRequestId.isBlank()) sb.append("request-id:").append(xRequestId.trim()).append(';');
        sb.append("ts:").append(ts).append(';');
        return sb.toString();
    }

    private byte[] hmac(String manifiesto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(clave.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(manifiesto.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 no disponible", e);
        }
    }
}
