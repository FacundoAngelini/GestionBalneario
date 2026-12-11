package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Schema(description = "Reserva cargada por el personal en el mostrador")
public record ReservaPresencialDTO(
        @NotNull @Schema(description = "UUID público del cliente, ya registrado", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") UUID clientePublicId,
        @NotNull @Schema(description = "Primer día de la reserva", example = "2027-01-10") LocalDate fechaInicio,
        @NotNull @Schema(description = "Último día de la reserva", example = "2027-01-10") LocalDate fechaFin,
        @NotNull EModalidad modalidad,
        @NotEmpty List<@NotNull(message = "Hay un recurso sin identificar") UUID> recursosPublicIds,
        @Schema(description = "true registra el cobro en el momento; false deja el cobro pendiente", example = "true") boolean cobrarAhora,
        // Solo con cobrarAhora: EFECTIVO (con descuento), TARJETA o MERCADO_PAGO (posnet). Vacío = EFECTIVO.
        @Schema(description = "Solo con cobrarAhora: EFECTIVO, TARJETA o MERCADO_PAGO (posnet). Vacío = EFECTIVO", example = "EFECTIVO") MetodoPago metodoPago
) {}