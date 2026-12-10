package com.Gestion.MiBalnearioGestion.Pedidos.Tareas;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.PedidoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;

import java.time.LocalDateTime;
import java.util.List;
@Slf4j
@Component
@RequiredArgsConstructor
public class PedidoPendienteScheduler {

    private final IPedidoRepository pedidoRepository;
    private final PedidoService pedidoService;
    private final IPagoRepository pagoRepository;

    // Sin transacción propia: cada cancelación corre en la suya y relee el pedido bloqueado,
    // así no se cancela un pedido que se cobró en efectivo mientras corría esta tarea.
    @Scheduled(fixedDelay = 60_000)
    public void cancelarPedidosVencidos() {
        LocalDateTime limite = LocalDateTime.now().minusMinutes(PedidoLugarEntity.MINUTOS_PARA_PAGAR_ONLINE);

        List<PedidoEntity> vencidos = pedidoRepository
                .findByEstadoPedidoAndFechaCreacionBefore(EEstadoPedido.PENDIENTE_PAGO, limite);

        if (vencidos.isEmpty()) return;

        for (PedidoEntity pedido : vencidos) {
            // Solo vencen los pedidos online con link de Mercado Pago pendiente.
            // Un pedido de mesa queda abierto mientras se cargan productos.
            if (pedido.getTipoPedido() == ETipoPedido.MESA) continue;
            // Un pedido para llevar que paga al entregar no vence: lo cobra el repartidor o se cancela a mano
            if (pedido instanceof PedidoLugarEntity lugar && lugar.isPagaAlEntregar()) continue;

            boolean esOnlineConLink = pagoRepository.findPagoPorPedidoLugar(pedido.getPublicId())
                    .filter(p -> p instanceof PagoPedidoLugarEntity pl && pl.getPreferenceIdMp() != null)
                    .isPresent();
            if (!esOnlineConLink) continue;

            try {
                pedidoService.cancelarPedido(pedido.getPublicId());
                log.info("Pedido {} cancelado por falta de pago (más de 10 minutos).", pedido.getPublicId());
            } catch (Exception e) {
                log.error("Error al cancelar automáticamente el pedido {}: {}", pedido.getPublicId(), e.getMessage());
            }
        }
    }
}