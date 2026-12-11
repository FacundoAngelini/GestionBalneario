package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** Cómo se cobró un pedido. Lo arma IPagoRepository.cobrosDePedidos, en una sola consulta por lista. */
@Schema(description = "Cómo se cobró un pedido pagado")
public record CobroPedidoDTO(
        @JsonIgnore UUID pedidoPublicId,
        @Schema(description = "Lo que se cobró, con el descuento aplicado", example = "2700.0") double monto,
        @Schema(description = "Porcentaje de descuento aplicado", example = "10.0") double descuentoPorcentaje,
        MetodoPago metodoPago,
        @Schema(description = "true si lo pagó el cliente online con Mercado Pago; false en efectivo o posnet") boolean online) {
}
