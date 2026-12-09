package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * "Foto" de un pago de Mercado Pago que quedó para devolver, para el aviso al personal.
 * Datos simples, armados dentro de la transacción: no hay relaciones lazy que puedan fallar en otro hilo.
 *
 * @param operacion  "Reserva" o "Pedido"
 * @param codigo     publicId de la reserva o del pedido
 * @param estado     estado de la reserva o del pedido cuando llegó el pago
 * @param paymentIdMp id del pago en Mercado Pago (para buscarlo y devolverlo)
 */
public record DatosPagoADevolverEmail(
        String operacion,
        UUID codigo,
        String estado,
        String clienteNombre,
        String clienteEmail,
        BigDecimal monto,
        String moneda,
        String paymentIdMp,
        LocalDateTime fechaRegistro
) {
}
