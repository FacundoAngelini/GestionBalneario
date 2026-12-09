package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Detalle de un pago (C.7): el resumen, su reserva o su pedido y sus pagos a devolver. */
public record PagoDetalleDTO(
        PagoResumenDTO resumen,
        @Schema(description = "Id del pago en Mercado Pago; null si no se pagó online")
        String paymentIdMp,
        @Schema(description = "Email del cliente; solo para ADMIN y GERENTE")
        String clienteEmail,
        @Schema(description = "Presente solo si el pago es de una reserva")
        Reserva reserva,
        @Schema(description = "Presente solo si el pago es de un pedido")
        Pedido pedido,
        @Schema(description = "Pagos a devolver vinculados a este pago, el más nuevo primero")
        List<PagoADevolverDTO> devoluciones
) {
    public record Reserva(
            UUID publicId,
            EReservaEstado estado,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            double montoTotal,
            List<String> recursos
    ) {}

    public record Pedido(
            UUID publicId,
            ETipoPedido tipoPedido,
            @Schema(description = "Carpa, sombrilla o mesa donde se entrega")
            String lugar,
            EEstadoPedido estadoPedido,
            EEstadoCocina estadoCocina,
            LocalDateTime fechaCreacion
    ) {}
}
