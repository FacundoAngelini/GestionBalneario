package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Lo que el cliente ve de sus pagos a devolver (C.6c). Versión reducida de PagoADevolverDTO: sin el detalle
 * interno, sin el motivo que escribió el personal ni quién registró la devolución.
 */
public record DevolucionClienteDTO(
        @Schema(description = "RESERVA o PEDIDO")
        PagoADevolverDTO.Origen origen,
        UUID origenPublicId,
        EMotivoDevolucion motivo,
        EEstadoDevolucion estado,
        @Schema(description = "Monto del pago a devolver (puede ser null si Mercado Pago no lo informó)")
        BigDecimal monto,
        String moneda,
        MetodoPago metodoPago,
        @Schema(description = "true si fue un pago online (se devuelve desde Mercado Pago)")
        boolean online,
        LocalDateTime fechaRegistro,
        @Schema(description = "Fecha de la devolución; null mientras está PENDIENTE")
        LocalDate fechaDevolucion,
        @Schema(description = "Monto devuelto; null mientras está PENDIENTE")
        BigDecimal montoDevuelto
) {}
