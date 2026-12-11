package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Data
@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "DTO de respuesta que representa el estado consolidado y el detalle completo de un pedido procesado")
public class PedidoResponse {

    @Schema(description = "UUID público único del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
    private UUID publicId;

    @Schema(description = "Fecha en la que se registró y dio de alta el pedido", example = "2026-06-16")
    private LocalDate fechaPedido;

    @Schema(description = "Fecha y hora en que se creó el pedido", example = "2026-12-09T13:05:12")
    private LocalDateTime fechaCreacion;

    @Schema(description = "Solo pedido online sin pagar: hasta cuándo se puede pagar (creación + 10 minutos). Null en el resto", example = "2026-12-09T13:15:12")
    private LocalDateTime vencimientoPago;

    @Schema(description = "Modalidad o tipo de pedido registrado", implementation = ETipoPedido.class)
    private ETipoPedido tipoPedido;

    @Schema(description = "Estado de pago del pedido (PENDIENTE_PAGO, CONFIRMADO o CANCELADO). El avance en cocina y entrega está en estadoCocina", implementation = EEstadoPedido.class)
    private EEstadoPedido estadoPedido;

    @Schema(description = "Listado detallado de los productos adquiridos, cantidades y precios históricos facturados")
    private List<DetallePedidoResponse> detalles;

    @Schema(description = "Lista de UUIDs públicos de los empleados involucrados en el pedido (Ej: mozo que tomó el pedido, repartidor que lo entregó)", example = "[\"3b2c1d0a-4e5f-6a7b-8c9d-0e1f2a3b4c5d\"]")
    private List<UUID> empleadosIds;

    @Schema(description = "Avance en cocina y entrega", implementation = EEstadoCocina.class)
    private EEstadoCocina estadoCocina;

    @Schema(description = "Dónde se entrega o atiende el pedido", example = "Carpa 12 — Pasillo 3")
    private String ubicacion;

    @Schema(description = "Total del pedido", example = "12000.0")
    private double total;

    @Schema(description = "Nombre del cliente (null en pedidos de mesa o de mostrador)")
    private String clienteNombre;

    @Schema(description = "Link de Mercado Pago del pedido online: al crearlo y en GET /pedidos/mios mientras no venció; null en el resto", example = "https://link.mercadopago.com.ar/checkout/v1/payment/123456")
    private String linkPago;

    @Schema(description = "Solo mesas: true si la cuenta está cerrada y no acepta más ítems")
    private boolean cuentaCerrada;

    @Schema(description = "Solo mesas: momento en que se cerró la cuenta", example = "2026-12-02T21:15:00")
    private LocalDateTime fechaCierreCuenta;

    @Schema(description = "Solo pedidos para llevar: true si lo cobra el repartidor al entregar")
    private boolean pagaAlEntregar;

    @Schema(description = "Solo en GET /pedidos y con el pedido pagado: cuánto, cómo y con qué descuento se cobró. Null en el resto")
    private CobroPedidoDTO cobro;
}