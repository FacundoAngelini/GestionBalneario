package com.Gestion.MiBalnearioGestion.Clientes.dto;

import jakarta.validation.constraints.Size;

/** Pedido del cliente para cancelar una reserva pagada. cancelarCocherasAsociadas: ya se le avisó y lo confirmó. */
public record PedidoCancelacionDTO(
        @Size(max = 300, message = "El comentario puede tener hasta 300 caracteres")
        String comentario,
        Boolean cancelarCocherasAsociadas
) {}
