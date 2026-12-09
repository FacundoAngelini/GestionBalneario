package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/** Pago a devolver, con su origen (reserva o pedido) y, si ya se devolvió, los datos de la devolución. */
public record PagoADevolverDTO(
        UUID publicId,
        EEstadoDevolucion estado,
        EMotivoDevolucion motivo,
        String detalle,
        @Schema(description = "Monto a devolver (puede ser null si Mercado Pago no lo informó)")
        BigDecimal monto,
        String moneda,
        MetodoPago metodoPago,
        @Schema(description = "Id del pago en Mercado Pago; null en un cobro del mostrador")
        String paymentIdMp,
        LocalDateTime fechaRegistro,
        @Schema(description = "RESERVA o PEDIDO; null si la referencia de Mercado Pago no se reconoció")
        Origen origen,
        UUID origenPublicId,
        String clienteNombre,
        String clienteEmail,
        @Schema(description = "Datos de la devolución; null mientras está PENDIENTE")
        Devolucion devolucion
) {
    public enum Origen { RESERVA, PEDIDO }

    public record Devolucion(
            LocalDate fecha,
            BigDecimal monto,
            String motivo,
            String registradaPor,
            LocalDateTime fechaRegistro
    ) {}
}
