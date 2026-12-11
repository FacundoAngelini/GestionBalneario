package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.RecursoResumenDTO;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Schema(description = "Comprobante interno del cobro de una reserva. No es un comprobante fiscal")
public record CobroComprobanteDTO(
        @Schema(description = "UUID público del ticket") UUID ticketPublicId,
        @Schema(description = "UUID público de la reserva") UUID reservaPublicId,
        @Schema(description = "Fecha y hora del cobro") LocalDateTime fecha,
        String clienteNombre,
        @Schema(description = "DNI del cliente", example = "30111222") Integer clienteDni,
        List<RecursoResumenDTO> recursos,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        EModalidad modalidad,
        @Schema(description = "Monto antes del descuento", example = "75000.0") double subtotal,
        @Schema(description = "Descuento por efectivo aplicado, en %; 0 con otro medio", example = "10.0") double descuentoPorcentaje,
        @Schema(description = "Descuento en pesos", example = "7500.0") double descuentoMonto,
        @Schema(description = "Monto cobrado", example = "67500.0") double total,
        MetodoPago metodoPago,
        @Schema(description = "Usuario que registró el cobro") String cobradoPor,
        @Schema(description = "Nombre del empleado que cobró") String empleado
) {}