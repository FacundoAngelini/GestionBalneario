package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.TicketDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
@Slf4j
@Service
@RequiredArgsConstructor
public class PagoPedidoGastronomicoService implements IPagoPedidoGastronomicoService {

    private final IPedidoRepository pedidoRepository;
    private final IPagoRepository pagoRepository;
    private final ITicketRepository ticketRepository;
    private final EmpleadosRepositorio empleadoRepository;

    @Transactional
    @Override
    public TicketDTO procesarPagoPresencial(UUID pedidoPublicId,
                                            UUID empleadoPublicId,
                                            MetodoPago metodo) {

        EmpleadoEntity empleadoCaja = empleadoRepository.findByPublicId(empleadoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empleado no identificado", empleadoPublicId.toString()));

        PedidoEntity pedido = pedidoRepository.findByPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));

        TicketEntity ticket = registrarCobro(pedido, empleadoCaja, metodo);

        return TicketDTO.builder()
                .publicId(ticket.getPublicId())
                .fechaTicket(ticket.getFechaTicket())
                .total(ticket.getTotal())
                .empleadoPublicId(empleadoCaja.getPublicId())
                .pagoPublicId(ticket.getPagoEntity().getPublicId())
                .pedidoPublicId(pedidoPublicId)
                .build();
    }

    /**
     * Registra el pago presencial de un pedido, lo pasa a CONFIRMADO y emite el ticket.
     * El empleado puede ser null (por ejemplo, el admin, que no es empleado).
     * Una mesa solo se cobra con la cuenta cerrada (6C.2).
     */
    @Transactional
    @Override
    public TicketEntity registrarCobro(PedidoEntity pedido, EmpleadoEntity empleadoCaja, MetodoPago metodo) {
        if (pedido.getEstadoPedido() == EEstadoPedido.CONFIRMADO) {
            throw new DatosInvalidoException("El pedido ya está confirmado y pagado.", "PedidoEntity");
        }
        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new AccionInvalidaException("No se puede pagar un pedido cancelado.", "PedidoEntity");
        }
        if (pedido.getTipoPedido() == ETipoPedido.MESA
                && !(pedido instanceof PedidoLugarEntity mesa && mesa.isCuentaCerrada())) {
            throw new DatosInvalidoException("Primero hay que cerrar la cuenta de la mesa.", "PedidoEntity");
        }

        double montoTotal = pedido.getDetallePedidos().stream()
                .mapToDouble(DetallePedidoEntity::getPrecio)
                .sum();

        PagoEntity pago;
        if (pedido instanceof PedidoLugarEntity pedidoLugar) {
            pago = PagoPedidoLugarEntity.builder()
                    .monto(montoTotal)
                    .eestadoPago(EestadoPago.PAGADO)
                    .fechaPago(LocalDate.now())
                    .metodoPago(metodo)
                    .descuento(0.0)
                    .pedido(pedidoLugar)
                    .build();
        } else {
            pago = PagoPedidoMesaEntity.builder()
                    .monto(montoTotal)
                    .eestadoPago(EestadoPago.PAGADO)
                    .fechaPago(LocalDate.now())
                    .metodoPago(metodo)
                    .descuento(0.0)
                    .pedidoMesa((PedidoMesaEntity) pedido)
                    .build();
        }

        pago = pagoRepository.save(pago);
        pagoRepository.flush();

        pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
        pedidoRepository.save(pedido);

        return ticketRepository.save(TicketEntity.builder()
                .fechaTicket(LocalDateTime.now())
                .total(montoTotal)
                .pagoEntity(pago)
                .empleado(empleadoCaja)
                .build());
    }
}