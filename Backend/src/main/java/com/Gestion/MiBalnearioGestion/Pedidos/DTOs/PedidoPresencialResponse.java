package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado del alta de un pedido para llevar del cajero (6C.4)")
public record PedidoPresencialResponse(

        @Schema(description = "Pedido creado")
        PedidoResponse pedido,

        @Schema(description = "Ticket para imprimir si pagó al hacer el pedido; null si lo cobra el repartidor al entregar")
        TicketPedidoDTO ticket
) {}
