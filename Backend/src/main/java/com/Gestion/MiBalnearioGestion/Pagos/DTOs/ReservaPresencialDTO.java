package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ReservaPresencialDTO(
        @NotNull UUID clientePublicId,
        @NotNull LocalDate fechaInicio,
        @NotNull LocalDate fechaFin,
        @NotNull EModalidad modalidad,
        @NotEmpty List<@NotNull(message = "Hay un recurso sin identificar") UUID> recursosPublicIds,
        boolean cobrarAhora,
        // Solo con cobrarAhora: EFECTIVO (con descuento), TARJETA o MERCADO_PAGO (posnet). Vacío = EFECTIVO.
        MetodoPago metodoPago
) {}