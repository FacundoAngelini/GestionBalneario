package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Builder
@Schema(description = "Ticket de un pedido pagado, con todo lo necesario para imprimirlo")
public record TicketPedidoDTO(

        @Schema(description = "UUID público del ticket")
        UUID ticketPublicId,

        @Schema(description = "Fecha y hora de emisión", example = "2026-12-02T21:30:00")
        LocalDateTime fechaTicket,

        @Schema(description = "UUID público del pedido")
        UUID pedidoPublicId,

        @Schema(description = "Dónde se consumió el pedido", example = "Mesa 12")
        String ubicacion,

        @Schema(description = "Líneas del pedido")
        List<Linea> lineas,

        @Schema(description = "Suma de las líneas, antes del descuento", example = "20000.0")
        double subtotal,

        @Schema(description = "Porcentaje de descuento aplicado (por pago en efectivo)", example = "7.5")
        double descuentoPorcentaje,

        @Schema(description = "Importe descontado", example = "1500.0")
        double descuentoMonto,

        @Schema(description = "Total cobrado, con el descuento aplicado", example = "18500.0")
        double total,

        @Schema(description = "Medio de pago", implementation = MetodoPago.class)
        MetodoPago metodoPago,

        @Schema(description = "Nombre y apellido del empleado que cobró", example = "Juan Pérez")
        String empleado
) {
    @Builder
    @Schema(description = "Una línea del ticket")
    public record Linea(String producto, int cantidad, double precioUnitario, double subtotal) {}
}
