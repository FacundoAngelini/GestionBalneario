package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * GET /pagos/pedido/{id}: busca el pago con la consulta de pedidos de lugar (todos los pedidos, mesa incluida,
 * son PedidoLugarEntity). La consulta anterior, con TREAT a PagoPedidoMesaEntity, no devolvía nada (404).
 */
@ExtendWith(MockitoExtension.class)
class PagoServiceObtenerPagoPorPedidoTest {

    @Mock private IPagoRepository pagoRepository;

    @InjectMocks private PagoService pagoService;

    @Test
    void devuelveElPagoDelPedido() {
        UUID pedidoId = UUID.randomUUID();
        PagoPedidoLugarEntity pago = PagoPedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .monto(10.0)
                .eestadoPago(EestadoPago.PAGADO)
                .fechaPago(LocalDate.now())
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .build();
        when(pagoRepository.findPagoPorPedidoLugar(pedidoId)).thenReturn(Optional.of(pago));

        PagoDTO dto = pagoService.obtenerPagoPorPedido(pedidoId);

        assertEquals(pago.getPublicId(), dto.getPublicId());
        assertEquals(EestadoPago.PAGADO, dto.getEestadoPago());
        assertEquals(MetodoPago.MERCADO_PAGO, dto.getMetodoPago());
        assertEquals(10.0, dto.getMonto());
    }

    @Test
    void sinPagoDa404() {
        UUID pedidoId = UUID.randomUUID();
        when(pagoRepository.findPagoPorPedidoLugar(pedidoId)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> pagoService.obtenerPagoPorPedido(pedidoId));
    }
}
