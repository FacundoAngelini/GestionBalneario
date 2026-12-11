package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cobro de una reserva en el balneario")
public record CobroRequestDTO(@Schema(description = "EFECTIVO, TARJETA o MERCADO_PAGO (posnet). Vacío = EFECTIVO. TRANSFERENCIA no se acepta", example = "EFECTIVO") MetodoPago metodoPago) {}