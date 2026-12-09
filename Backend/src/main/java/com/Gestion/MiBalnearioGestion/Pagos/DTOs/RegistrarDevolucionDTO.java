package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Devolución hecha a mano (panel de Mercado Pago o caja). Quién la registró se toma del token. */
public record RegistrarDevolucionDTO(
        @NotNull(message = "La fecha de la devolución es obligatoria")
        @PastOrPresent(message = "La fecha de la devolución no puede ser futura")
        LocalDate fecha,

        @NotNull(message = "El monto devuelto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto devuelto tiene que ser mayor a 0")
        @Digits(integer = 10, fraction = 2, message = "El monto admite hasta 2 decimales")
        BigDecimal monto,

        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 500, message = "El motivo debe tener entre 5 y 500 caracteres")
        String motivo
) {}
