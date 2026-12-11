package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Configuración de cobro")
public record ConfiguracionPagoDTO(@NotNull @Schema(description = "Descuento por pago en efectivo, en %: de 0 a 50", example = "10.0") Double descuentoEfectivo) {}