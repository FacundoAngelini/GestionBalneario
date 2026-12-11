package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.UUID;


@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "DTO de solicitud para registrar un pedido a ser entregado en un punto físico del establecimiento (carpa, sombrilla, etc.)")
public class PedidoLugarDTO extends PedidoRequest {

    @Schema(description = "UUID público del recurso físico donde se encuentra el cliente y se entregará el pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
    @NotNull(message = "Debe indicar el recurso (carpa o sombrilla)")
    private UUID recursoPublicId;

    // Obligatorio solo en el pedido online: lo valida PedidoService.crearPedidoLugarOnline
    @Schema(description = "UUID público del cliente que efectúa la compra. Obligatorio en el pedido online; opcional en mesa y presencial", example = "f5e4d3c2-b1a0-9f8e-7d6c-5b4a3f2e1d0c")
    private UUID clienteId;

    @Schema(description = "Solo pedido para llevar del cajero: EFECTIVO (con el descuento configurado) o MERCADO_PAGO (posnet) si paga ahora; vacío si paga al entregar", implementation = MetodoPago.class)
    private MetodoPago metodoPago;

    @Schema(description = "Solo pedido para llevar del cajero: true si lo cobra el repartidor al entregar (en efectivo o con posnet). Entra a cocina sin pagar.", example = "false")
    private Boolean pagaAlEntregar;
}