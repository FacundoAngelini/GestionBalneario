package com.Gestion.MiBalnearioGestion.Pedidos.Mappers;

import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** La línea guarda el importe total; el DTO informa el precio de una unidad, y el total del pedido no cambia. */
class PedidoMapperTest {

    @Test
    void elPrecioDeLaLineaEsElUnitario() {
        // 2 flanes de $1000: la línea guarda $2000
        DetallePedidoEntity flanes = DetallePedidoEntity.builder().cantidad(2).precio(2000.0).build();
        PedidoResponse respuesta = new PedidoMapper().convertToResponseDTO(
                PedidoLugarEntity.builder().detallePedidos(List.of(flanes)).build());

        assertEquals(1000.0, respuesta.getDetalles().getFirst().getPrecio());
        assertEquals(2000.0, respuesta.getTotal());
    }
}
