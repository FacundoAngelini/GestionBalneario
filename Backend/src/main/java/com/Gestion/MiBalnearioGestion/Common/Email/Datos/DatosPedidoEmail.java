package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;

import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Collectors;

public record DatosPedidoEmail(
        String clienteNombre,
        String clienteEmail,
        UUID codigo,
        LocalDate fecha,
        String tipo,
        String productos,
        double total
) {

    /** Llamar SIEMPRE dentro de la transacción: acá se leen cliente, detalles y productos (lazy). */
    public static DatosPedidoEmail de(PedidoLugarEntity pedido) {
        String productos = pedido.getDetallePedidos().stream()
                .map(d -> d.getProducto().getNombre()
                        + " x" + d.getCantidad()
                        + " — $" + d.getPrecio())
                .collect(Collectors.joining("\n"));

        double total = pedido.getDetallePedidos().stream()
                .mapToDouble(DetallePedidoEntity::getPrecio)
                .sum();

        return new DatosPedidoEmail(
                pedido.getCliente().getNombre(),
                pedido.getCliente().getEmail(),
                pedido.getPublicId(),
                pedido.getFechaPedido(),
                String.valueOf(pedido.getTipoPedido()),
                productos,
                total);
    }
}