package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Una reserva vista desde la ficha del cliente. */
@Schema(description = "Una reserva vista desde la ficha del cliente")
public record ReservaResumenDTO(
        @Schema(description = "UUID público de la reserva") UUID publicId, LocalDate fechaInicio, LocalDate fechaFin, EModalidad modalidad,
        EReservaEstado estadoReserva, @Schema(description = "Monto total de la reserva", example = "75000.0") double montoTotal, @Schema(description = "Nombres de los recursos reservados") List<String> recursos) {}