package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPedidoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosTicketEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CotizacionEfectivoDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
@Slf4j
@Service
@RequiredArgsConstructor
public class PagoPedidoGastronomicoService implements IPagoPedidoGastronomicoService {

    private final IPedidoRepository pedidoRepository;
    private final IPagoRepository pagoRepository;
    private final ITicketRepository ticketRepository;
    private final ConfiguracionPagoService configuracionPago;
    private final MercadoPagoService mercadoPagoService;
    private final EmailService emailService;
    private final Notificador notificador;

    /**
     * Registra el pago presencial de un pedido, lo pasa a CONFIRMADO y emite el ticket (6C.3).
     * <ul>
     *   <li>El pedido tiene que venir de {@link IPedidoRepository#bloquearPorPublicId}: así dos cobros
     *       simultáneos se ordenan y el segundo ve el pedido ya cobrado.</li>
     *   <li>Solo se cobra un pedido en PENDIENTE_PAGO, con productos; una mesa, con la cuenta cerrada.</li>
     *   <li>Si el pedido ya tenía un pago (link de Mercado Pago pendiente), se reutiliza ese registro
     *       y se invalida el link: un pedido tiene un solo pago y un solo ticket.</li>
     *   <li>En EFECTIVO se aplica el descuento configurado; con otros medios, ninguno.</li>
     *   <li>No cambia el estado de cocina: una mesa ya estaba en cocina y un pedido de carpa o
     *       sombrilla entra al quedar CONFIRMADO.</li>
     * </ul>
     * El empleado puede ser null (por ejemplo, el admin, que no es empleado).
     */
    @Transactional
    @Override
    public TicketEntity registrarCobro(PedidoEntity pedido, EmpleadoEntity empleadoCaja, MetodoPago metodo) {
        double subtotal = validarPedidoParaCobro(pedido);

        double descuento = metodo == MetodoPago.EFECTIVO ? configuracionPago.obtener().getDescuentoEfectivo() : 0.0;
        double monto = Math.round(subtotal * (1 - descuento / 100.0) * 100.0) / 100.0;
        LocalDateTime ahora = LocalDateTime.now();

        PagoEntity pago;
        if (pedido instanceof PedidoLugarEntity pedidoLugar) {
            PagoPedidoLugarEntity existente = pagoRepository.findPagoPorPedidoLugar(pedido.getPublicId())
                    .map(PagoPedidoLugarEntity.class::cast)
                    .orElse(null);

            if (existente != null && (existente.getEestadoPago() == EestadoPago.PAGADO
                    || existente.getEestadoPago() == EestadoPago.EN_PROCESO)) {
                throw new EntidadExistenteException(
                        "El pedido ya tiene un pago " + existente.getEestadoPago() + " en Mercado Pago.", "PagoEntity");
            }

            if (existente != null && existente.getPreferenceIdMp() != null) {
                mercadoPagoService.invalidarPreferenciaPago(existente.getPreferenceIdMp(), pedido.getFechaCreacion());
            }

            PagoPedidoLugarEntity pagoLugar = existente != null
                    ? existente
                    : PagoPedidoLugarEntity.builder().publicId(UUID.randomUUID()).pedido(pedidoLugar).build();
            pago = pagoLugar;
        } else {
            pago = PagoPedidoMesaEntity.builder()
                    .publicId(UUID.randomUUID())
                    .pedidoMesa((PedidoMesaEntity) pedido)
                    .build();
        }

        pago.setMonto(monto);
        pago.setEestadoPago(EestadoPago.PAGADO);
        pago.setFechaPago(ahora.toLocalDate());
        pago.setMetodoPago(metodo);
        pago.setDescuento(descuento);
        PagoEntity guardado = pagoRepository.save(pago);

        pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
        if (pedido.getEstadoCocina() == null) {
            pedido.setEstadoCocina(EEstadoCocina.PENDIENTE);
        }
        pedidoRepository.save(pedido);

        TicketEntity ticket = ticketRepository.findByPagoEntityId(guardado.getId())
                .orElseGet(() -> TicketEntity.builder().publicId(UUID.randomUUID()).pagoEntity(guardado).build());
        ticket.setFechaTicket(ahora);
        ticket.setTotal(monto);
        ticket.setEmpleado(empleadoCaja);
        ticket = ticketRepository.save(ticket);

        log.info("Pedido {} cobrado en {}: ${} ({} % de descuento)", pedido.getPublicId(), metodo, monto, descuento);

        if (pedido instanceof PedidoLugarEntity lugar && lugar.getCliente() != null) {
            DatosPedidoEmail datosPedido = DatosPedidoEmail.de(lugar);
            DatosTicketEmail datosTicket = DatosTicketEmail.de(ticket);
            notificador.despuesDelCommit("pago de pedido confirmado",
                    () -> emailService.confirmacionPagoPedido(datosPedido, datosTicket));
        }

        return ticket;
    }

    @Transactional
    @Override
    public CotizacionEfectivoDTO cotizarEfectivo(PedidoEntity pedido) {
        double subtotal = validarPedidoParaCobro(pedido);
        double descuento = configuracionPago.obtener().getDescuentoEfectivo();
        double total = Math.round(subtotal * (1 - descuento / 100.0) * 100.0) / 100.0;
        double descuentoMonto = Math.round((subtotal - total) * 100.0) / 100.0;
        return new CotizacionEfectivoDTO(subtotal, descuento, descuentoMonto, total);
    }

    private double validarPedidoParaCobro(PedidoEntity pedido) {
        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new ConflictoEstadoException("No se puede cobrar un pedido cancelado.");
        }
        if (pedido.getEstadoPedido() == EEstadoPedido.CONFIRMADO) {
            throw new EntidadExistenteException("El pedido ya está cobrado.", "PedidoEntity");
        }
        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            throw new ConflictoEstadoException(
                    "Solo se cobra un pedido pendiente de pago (estado actual: " + pedido.getEstadoPedido() + ").");
        }
        if (pedido.getDetallePedidos() == null || pedido.getDetallePedidos().isEmpty()) {
            throw new DatosInvalidoException("El pedido no tiene productos.", "PedidoEntity");
        }
        if (pedido.getTipoPedido() == ETipoPedido.MESA
                && !(pedido instanceof PedidoLugarEntity mesa && mesa.isCuentaCerrada())) {
            throw new ConflictoEstadoException("Primero hay que cerrar la cuenta de la mesa.");
        }

        double subtotal = pedido.getDetallePedidos().stream()
                .mapToDouble(DetallePedidoEntity::getPrecio)
                .sum();
        if (subtotal <= 0) {
            throw new DatosInvalidoException("El total del pedido tiene que ser mayor a 0.", "PedidoEntity");
        }
        return subtotal;
    }
}
