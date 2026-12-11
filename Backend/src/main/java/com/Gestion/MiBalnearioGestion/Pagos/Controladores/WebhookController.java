package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.AvisoPagoNoProcesableException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.MercadoPagoException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.WebhookFirmaValidador;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/public/webhooks")
@RequiredArgsConstructor
@Tag(name = "Webhooks Públicos", description = "Endpoints accesibles sin autenticación para la recepción de notificaciones asincrónicas de pasarelas de pago externas")
public class WebhookController {

    private final PagoService pagoService;
    private final WebhookFirmaValidador firmaValidador;

    @PostMapping("/mercadopago")
    @SecurityRequirements // público: sin candado
    @Operation(
            summary = "Recibir un aviso de pago de Mercado Pago (Webhook)",
            description = "Endpoint público que actúa como listener para Mercado Pago. Solo procesa avisos 'payment'; los demás se ignoran con 200. Los avisos 'payment' deben venir firmados (x-signature) con la clave secreta de la aplicación y con 'data.id' en la URL; si no, 401 (por eso se rechaza un IPN clásico, que solo trae 'id'). El estado del pago siempre se consulta a la API de Mercado Pago. Si el pago no se pudo procesar por una falla transitoria o inesperada responde 500, para que Mercado Pago reintente: un pago ya registrado no se duplica."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Aviso procesado, repetido, ignorado o imposible de procesar (id no numérico). Mercado Pago solo deja de reintentar con 200 o 201", content = @Content),
            @ApiResponse(responseCode = "400", description = "Estructura de petición malformada", content = @Content),
            @ApiResponse(responseCode = "401", description = "Aviso de pago sin firma, con firma inválida o fuera de tiempo", content = @Content),
            @ApiResponse(responseCode = "500", description = "No se pudo procesar el pago (base de datos, API de Mercado Pago o error inesperado): Mercado Pago reintenta", content = @Content)
    })
    public ResponseEntity<Void> recibirNotificacionMP(
            @Parameter(description = "Tipo de evento enviado por las IPN clásicas de MP. Ejemplo: 'payment'", example = "payment")
            @RequestParam(value = "type", required = false) String type,

            @Parameter(description = "Tópico de la notificación alternativa en IPN antiguas. Ejemplo: 'payment'", example = "payment")
            @RequestParam(value = "topic", required = false) String topic,

            @Parameter(description = "ID del recurso en los avisos IPN. Solo se usa con la validación de firma desactivada (pruebas)", example = "9988776655")
            @RequestParam(value = "id", required = false) String idQueryParam,

            @Parameter(description = "ID del recurso en los avisos Webhook (es el que firma Mercado Pago)", example = "9988776655")
            @RequestParam(value = "data.id", required = false) String dataIdQueryParam,

            @Parameter(description = "Firma del aviso: ts=<timestamp>,v1=<HMAC-SHA256 en hex>")
            @RequestHeader(value = "x-signature", required = false) String xSignature,

            @Parameter(description = "Identificador del envío; forma parte del manifiesto firmado")
            @RequestHeader(value = "x-request-id", required = false) String xRequestId,

            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Cuerpo de la notificación Webhook en formato JSON. Estructura dinámica de Mercado Pago que contiene la acción y el mapa de datos internos ('data.id').",
                    content = @Content(schema = @Schema(example = "{\"action\":\"payment.created\",\"api_version\":\"v1\",\"data\":{\"id\":\"1234567890\"},\"date_created\":\"2026-06-16T02:15:00Z\",\"id\":11223344,\"live_mode\":true,\"type\":\"payment\",\"user_id\":\"12345\"}"))
            )
            @RequestBody(required = false) Map<String, Object> data) {

        // Sin el body completo: alcanza con el tipo y los ids para seguir el aviso
        log.info("Webhook MP recibido: type={} topic={} id={} data.id={} action={}",
                type, topic, idQueryParam, dataIdQueryParam, data != null ? data.get("action") : null);

        boolean esPagoPorBody = data != null
                && ("payment".equals(data.get("type"))
                || (data.get("action") != null && data.get("action").toString().startsWith("payment")));

        boolean esPagoPorQuery = "payment".equals(type) || "payment".equals(topic);

        // Lo que no es un aviso de pago se ignora sin validar: no se procesa nada y el 200 evita reintentos.
        if (!esPagoPorBody && !esPagoPorQuery) {
            return ResponseEntity.ok().build();
        }

        String idDelBody = null;
        if (data != null && data.get("data") instanceof Map<?, ?> dataMap && dataMap.get("id") != null) {
            idDelBody = dataMap.get("id").toString();
        }

        String paymentId;
        if (firmaValidador.activa()) {
            // Solo se procesa el data.id de la URL, que es el que firma Mercado Pago.
            if (dataIdQueryParam == null || dataIdQueryParam.isBlank()) {
                log.warn("Webhook MP rechazado: aviso de pago sin data.id en la URL (no se puede validar la firma)");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            if (idDelBody != null && !idDelBody.equals(dataIdQueryParam.trim())) {
                log.warn("Webhook MP rechazado: el data.id del body no coincide con el de la URL");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            WebhookFirmaValidador.Resultado resultado = firmaValidador.validar(xSignature, xRequestId, dataIdQueryParam);
            if (resultado != WebhookFirmaValidador.Resultado.VALIDA) {
                log.warn("Webhook MP rechazado: firma {} (data.id={})", resultado, dataIdQueryParam);
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
            }
            paymentId = dataIdQueryParam.trim();
        } else {
            log.warn("ATENCIÓN: aviso de Mercado Pago procesado SIN validar la firma (MP_WEBHOOK_VALIDAR_FIRMA=false)");
            paymentId = esPagoPorBody ? idDelBody : (esPagoPorQuery ? idQueryParam : null);
        }

        if (paymentId == null) {
            log.warn("Webhook MP ignorado: aviso de pago sin id");
            return ResponseEntity.ok().build();
        }

        // Mercado Pago reintenta todo lo que no sea 200 o 201. Se resuelve acá y no en GlobalExcepcionHandler
        // para que una falla inesperada sea siempre 500. Reintentar es seguro: PagoService ignora el id ya registrado.
        try {
            pagoService.procesarNotificacionPago(paymentId);
            return ResponseEntity.ok().build();
        } catch (AvisoPagoNoProcesableException e) {
            log.warn("Webhook MP ignorado, no se puede procesar: {}", e.getMessage());
            return ResponseEntity.ok().build();
        } catch (MercadoPagoException e) {
            // Sin traza: el mensaje ya trae el pago y el código de la API
            log.error("Error procesando la notificación del pago {} (500, Mercado Pago reintenta): {}", paymentId, e.getMessage());
            return ResponseEntity.internalServerError().build();
        } catch (Exception e) {
            log.error("Error procesando la notificación del pago {} (500, Mercado Pago reintenta)", paymentId, e);
            return ResponseEntity.internalServerError().build();
        }
    }
}