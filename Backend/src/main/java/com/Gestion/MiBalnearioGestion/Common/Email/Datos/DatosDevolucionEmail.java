package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * "Foto" de una devolución registrada, para avisarle al cliente (C.6c). Datos simples, armados dentro de la
 * transacción. No incluye el motivo interno ni quién la registró.
 *
 * @param operacion     "Reserva" o "Pedido"
 * @param montoPago     monto del pago original; null si Mercado Pago no lo informó
 * @param medio         cómo se devolvió, en texto (por ejemplo, "Mercado Pago (online)" o "Efectivo")
 * @param online        true si fue un pago online: la devolución puede tardar en verse en la cuenta o tarjeta
 */
public record DatosDevolucionEmail(
        String clienteNombre,
        String clienteEmail,
        String operacion,
        UUID codigo,
        BigDecimal montoDevuelto,
        BigDecimal montoPago,
        LocalDate fecha,
        String medio,
        boolean online
) {
    /** Se devolvió menos que el pago. */
    public boolean parcial() {
        return montoPago != null && montoDevuelto != null && montoDevuelto.compareTo(montoPago) < 0;
    }
}
