package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Motivo obligatorio para cancelar un pedido ya pagado; queda en el pago a devolver junto con quién canceló. */
public record CancelarPedidoPagadoDTO(
        @NotBlank(message = "El motivo es obligatorio")
        @Size(min = 5, max = 300, message = "El motivo debe tener entre 5 y 300 caracteres")
        String motivo
) {}
