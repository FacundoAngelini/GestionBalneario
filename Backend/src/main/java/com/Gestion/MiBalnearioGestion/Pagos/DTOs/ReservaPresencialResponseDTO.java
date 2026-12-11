package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/** comprobante es null si la reserva se creó sin cobrar. */
@Schema(description = "Reserva creada en el mostrador")
public record ReservaPresencialResponseDTO(ReservaDTO reserva, @Schema(description = "Comprobante del cobro; null si no se cobró") CobroComprobanteDTO comprobante) {}