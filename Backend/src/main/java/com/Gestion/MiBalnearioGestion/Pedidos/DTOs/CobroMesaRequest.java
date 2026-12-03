package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Cobro de la cuenta de una mesa. El empleado que cobra se toma del token.")
public record CobroMesaRequest(

        @Schema(description = "Medio de pago: EFECTIVO o MERCADO_PAGO (posnet de Mercado Pago)", implementation = MetodoPago.class)
        @NotNull(message = "Debe indicar el medio de pago")
        MetodoPago metodoPago
) {}
