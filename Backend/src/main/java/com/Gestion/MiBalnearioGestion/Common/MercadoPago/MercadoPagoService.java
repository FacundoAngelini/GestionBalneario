package com.Gestion.MiBalnearioGestion.Common.MercadoPago;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AvisoPagoNoProcesableException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.MercadoPagoException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.client.preference.*;
import com.mercadopago.resources.payment.Payment;
import com.mercadopago.resources.preference.Preference;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
@Slf4j
@Service
public class MercadoPagoService {

    @Value("${mp.accesstoken}")
    private String accessToken;

    @Value("${mp.backurl.success}")
    private String backUrlSuccess;

    @Value("${mp.backurl.failure}")
    private String backUrlFailure;

    @Value("${mp.backurl.pending}")
    private String backUrlPending;

    @Value("${mp.webhook}")
    private String notificationUrl;

    @jakarta.annotation.PostConstruct
    public void init() {
        com.mercadopago.MercadoPagoConfig.setAccessToken(accessToken);
    }

    public record PreferenciaMP(String preferenceId, String initPoint) {}

    /** Qué se paga: viaja en la URL de vuelta para que el frontend sepa qué consultar (nunca para dar el pago por hecho). */
    public enum OperacionPago {
        RESERVA("reserva"),
        PEDIDO("pedido");

        private final String valorUrl;

        OperacionPago(String valorUrl) {
            this.valorUrl = valorUrl;
        }
    }

    public PreferenciaMP crearPreferenciaPago(UUID publicIdPago, double monto, String descripcionItem, int minutosVigencia,
                                              OperacionPago operacion, UUID operacionPublicId) {
        try {

            PreferenceItemRequest item = PreferenceItemRequest.builder()
                    .id(publicIdPago.toString())
                    .title(descripcionItem)
                    .quantity(1)
                    .unitPrice(BigDecimal.valueOf(monto))
                    .currencyId("ARS")
                    .build();

            List<PreferenceItemRequest> items = List.of(item);

            PreferenceBackUrlsRequest backUrls = PreferenceBackUrlsRequest.builder()
                    .success(urlDeVuelta(backUrlSuccess, operacion, operacionPublicId))
                    .failure(urlDeVuelta(backUrlFailure, operacion, operacionPublicId))
                    .pending(urlDeVuelta(backUrlPending, operacion, operacionPublicId))
                    .build();

            OffsetDateTime ahora = OffsetDateTime.now();

            PreferenceRequest preferenceRequest = PreferenceRequest.builder()
                    .items(items)
                    .backUrls(backUrls)
                    .externalReference(publicIdPago.toString())
                    .notificationUrl(notificationUrl)
                    .autoReturn("approved")
                    .expires(true)
                    .expirationDateFrom(ahora)
                    .expirationDateTo(ahora.plusMinutes(minutosVigencia))
                    .build();

            PreferenceClient client = new PreferenceClient();
            Preference preference = client.create(preferenceRequest);

            return new PreferenciaMP(preference.getId(), preference.getInitPoint());

        } catch (com.mercadopago.exceptions.MPApiException e) {
            // La respuesta de la API queda solo en el log: nunca viaja al cliente
            log.error("Mercado Pago rechazó la preferencia del pago {}: código {}, respuesta {}", publicIdPago,
                    e.getApiResponse() != null ? e.getApiResponse().getStatusCode() : null,
                    e.getApiResponse() != null ? e.getApiResponse().getContent() : e.getMessage());
            throw new MercadoPagoException("Mercado Pago rechazó la preferencia del pago " + publicIdPago, e);
        } catch (Exception e) {
            throw new MercadoPagoException("No se pudo crear la preferencia del pago " + publicIdPago + " en Mercado Pago", e);
        }
    }

    static String urlDeVuelta(String base, OperacionPago operacion, UUID operacionPublicId) {
        return UriComponentsBuilder.fromUriString(base)
                .queryParam("tipo", operacion.valorUrl)
                .queryParam("id", operacionPublicId)
                .toUriString();
    }

    /** Lo que el webhook necesita de un pago de Mercado Pago. El monto puede venir null si Mercado Pago no lo informa. */
    public record PagoMP(String id, String estado, String referenciaExterna, BigDecimal monto, String moneda) {
        public boolean aprobado() {
            return "approved".equals(estado);
        }
    }

    /**
     * Consulta un pago en la API de Mercado Pago. Si falla, lanza una excepción y el webhook no registra nada:
     * <ul>
     *   <li>{@link AvisoPagoNoProcesableException}: el id no es numérico; reintentar no sirve.</li>
     *   <li>{@link MercadoPagoException}: cualquier respuesta de error de la API o falla de comunicación; se
     *       reintenta. Incluye el 404 (el pago puede no estar disponible todavía, o el token ser de otra cuenta)
     *       y el 400 (el SDK también informa así algunas fallas de red).</li>
     * </ul>
     */
    public PagoMP consultarPago(String paymentId) {
        long id;
        try {
            id = Long.parseLong(paymentId);
        } catch (NumberFormatException e) {
            throw new AvisoPagoNoProcesableException("El id del pago de Mercado Pago no es numérico", e);
        }
        try {
            Payment payment = new PaymentClient().get(id);
            return new PagoMP(
                    payment.getId() == null ? paymentId : payment.getId().toString(),
                    payment.getStatus(),
                    payment.getExternalReference(),
                    payment.getTransactionAmount(),
                    payment.getCurrencyId());
        } catch (com.mercadopago.exceptions.MPApiException e) {
            String motivo = e.getStatusCode() == 404
                    ? "Mercado Pago no encuentra el pago " + paymentId
                            + " (404): puede no estar disponible todavía o el token ser de otra cuenta"
                    : "No se pudo consultar el pago " + paymentId + " en Mercado Pago (código " + e.getStatusCode() + ")";
            throw new MercadoPagoException(motivo, e);
        } catch (com.mercadopago.exceptions.MPException e) {
            throw new MercadoPagoException("No se pudo consultar el pago " + paymentId
                    + " en Mercado Pago (falla de comunicación: " + e.getMessage() + ")", e);
        }
    }

    public void invalidarPreferenciaPago(String preferenceId, LocalDateTime fechaCreacion) {
        if (preferenceId == null || preferenceId.isBlank()) return;

        try {
            PreferenceClient client = new PreferenceClient();

            OffsetDateTime fechaExpiracionPasada = fechaCreacion
                    .atZone(ZoneId.systemDefault())
                    .toOffsetDateTime()
                    .minusMinutes(5);

            PreferenceRequest updateRequest = PreferenceRequest.builder()
                    .expires(true)
                    .expirationDateTo(fechaExpiracionPasada)
                    .build();

            client.update(preferenceId, updateRequest);
            log.info("Preferencia de Mercado Pago {} invalidada (vencimiento puesto en el pasado)", preferenceId);

        } catch (Exception e) {
            log.warn("No se pudo invalidar la preferencia {} en Mercado Pago: {}", preferenceId, e.getMessage());
        }
    }
}