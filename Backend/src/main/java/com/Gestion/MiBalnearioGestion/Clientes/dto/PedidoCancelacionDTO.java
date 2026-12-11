package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** Pedido del cliente para cancelar una reserva pagada. cancelarCocherasAsociadas: ya se le avisó y lo confirmó. */
@Schema(description = "Pedido del cliente para cancelar una reserva pagada")
public record PedidoCancelacionDTO(
        @Size(max = 300, message = "El comentario puede tener hasta 300 caracteres")
        @Schema(description = "Comentario opcional, hasta 300 caracteres") String comentario,
        @Schema(description = "true si el cliente confirmó que también se cancelen las cocheras que quedarían sin carpa ni sombrilla", example = "false") Boolean cancelarCocherasAsociadas
) {}
