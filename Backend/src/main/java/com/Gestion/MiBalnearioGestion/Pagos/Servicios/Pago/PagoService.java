package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoReservaMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Specification.PagoSpecification;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoMesaEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.mercadopago.MercadoPagoConfig;
import com.mercadopago.client.payment.PaymentClient;
import com.mercadopago.resources.payment.Payment;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosTicketEmail;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPedidoEmail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;


@Service
@RequiredArgsConstructor
@Slf4j
public class PagoService implements IPagoService {
    @Value("${mp.accesstoken}")
    private String accessToken;

    private final IPagoRepository pagoRepository;
    private final ITicketRepository ticketRepository;
    private final ReservaRepository reservaRepository;
    private final EmailService emailService;
    private final Notificador notificador;
    private final IPedidoRepository pedidoRepository;
    private final PagoMapper pagoMapper;
    private final MercadoPagoService mercadoPagoService;
    private final ReservaAuditoriaServicio auditoria;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    @Override
    public PagoDTO obtenerPagoPorPedido(UUID pedidoPublicId) {
        PagoEntity pago = pagoRepository.findByPedidoPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "No existe pago para el pedido", pedidoPublicId.toString()));

        return PagoDTO.builder()
                .publicId(pago.getPublicId())
                .monto(pago.getMonto())
                .eestadoPago(pago.getEestadoPago())
                .fechaPago(pago.getFechaPago())
                .metodoPago(pago.getMetodoPago())
                .build();
    }

    @Transactional
    @Override
    public synchronized void procesarNotificacionPago(String paymentIdMP) {
        try {
            MercadoPagoConfig.setAccessToken(accessToken);

            PaymentClient client = new PaymentClient();

            Payment payment;
            try {
                payment = client.get(Long.parseLong(paymentIdMP));
            } catch (com.mercadopago.exceptions.MPException | com.mercadopago.exceptions.MPApiException mpEx) {
                System.err.println("Error al consultar el pago en Mercado Pago: " + mpEx.getMessage());
                throw new RuntimeException("Error de comunicación con la API externa de Mercado Pago", mpEx);
            }

            UUID publicIdLocal = UUID.fromString(payment.getExternalReference());

            PagoEntity pagoGeneric = pagoRepository.findByPublicId(publicIdLocal)
                    .orElseThrow(() -> new RuntimeException("No existe el registro de pago local para ID: " + publicIdLocal));

            if (pagoGeneric.getEestadoPago() == EestadoPago.PAGADO) {
                log.warn("Mercado Pago avisó otra vez el pago {} (estado {}) de un cobro que ya estaba registrado. Normalmente es un aviso repetido del mismo pago; " +
                       "si el cliente pagó dos veces, hay que devolver uno desde Mercado Pago.", paymentIdMP, payment.getStatus());

                return;
            }

            System.out.println("Estado del pago MP: " + payment.getStatus());

            if ("approved".equals(payment.getStatus())) {
                registrarPagoAprobado(pagoGeneric, payment.getTransactionAmount().doubleValue(), paymentIdMP);
            }

        } catch (Exception e) {
            System.err.println("Error general procesando la notificación: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }

    /**
     * Registra un pago aprobado por Mercado Pago. Separado de la consulta a la API para poder probarlo.
     * Corre dentro de la transacción de procesarNotificacionPago.
     */
    void registrarPagoAprobado(PagoEntity pagoGeneric, double monto, String paymentIdMP) {
        if (pagoGeneric instanceof PagoReservaEntity pagoReserva) {
            registrarPagoDeReserva(pagoReserva, monto, paymentIdMP);
            return;
        }

        boolean yaExisteTicket = ticketRepository.existsByPagoEntityId(pagoGeneric.getId());
        if (yaExisteTicket) return;

        pagoGeneric.setEestadoPago(EestadoPago.PAGADO);
        pagoRepository.save(pagoGeneric);
        TicketEntity ticketGuardado = guardarTicket(pagoGeneric, monto);

        // El link de pago ya cumplió su función: se invalida para que no se pueda pagar dos veces
        if (pagoGeneric instanceof PagoPedidoLugarEntity pl) {
            mercadoPagoService.invalidarPreferenciaPago(pl.getPreferenceIdMp(), pl.getPedido().getFechaCreacion());
        }

        if (pagoGeneric instanceof PagoPedidoLugarEntity pagoPedidoLugar) {
            PedidoLugarEntity pedido = pagoPedidoLugar.getPedido();
            pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
            pedidoRepository.save(pedido);

            DatosPedidoEmail datosPedido = DatosPedidoEmail.de(pedido);
            DatosTicketEmail datosTicket = DatosTicketEmail.de(ticketGuardado);
            notificador.despuesDelCommit("pago de pedido confirmado",
                    () -> emailService.confirmacionPagoPedido(datosPedido, datosTicket));

        } else if (pagoGeneric instanceof PagoPedidoMesaEntity pagoPedidoMesa) {
            PedidoMesaEntity pedidoMesa = pagoPedidoMesa.getPedidoMesa();
            pedidoMesa.setEstadoPedido(EEstadoPedido.CONFIRMADO);
            pedidoRepository.save(pedidoMesa);
        }
    }

    /**
     * Pago online aprobado de una reserva. La reserva se relee bloqueada (el cobro en el mostrador y el
     * vencimiento también la bloquean). Solo se confirma si sigue PENDIENTE: una reserva cancelada, vencida o
     * rechazada no revive, porque su recurso pudo haberse reservado de nuevo. En ese caso el pago queda
     * registrado (la plata entró) y se marca para devolver desde Mercado Pago.
     */
    private void registrarPagoDeReserva(PagoReservaEntity pagoReserva, double monto, String paymentIdMP) {
        ReservaEntity reserva = pagoReserva.getReserva();
        entityManager.refresh(reserva, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(pagoReserva);

        if (pagoReserva.getEestadoPago() == EestadoPago.PAGADO) {
            // Se cobró en el mostrador mientras el cliente pagaba online: hay dos pagos
            log.warn("Llegó el pago online {} de la reserva {}, que ya estaba cobrada. Hay que devolverlo desde Mercado Pago.",
                    paymentIdMP, reserva.getPublicId());
            auditoria.marcarParaRevisar(reserva,
                    "Llegó un pago online de $" + monto + " (Mercado Pago " + paymentIdMP
                            + ") con la reserva ya cobrada: devolverlo desde Mercado Pago");
            return;
        }
        if (ticketRepository.existsByPagoEntityId(pagoReserva.getId())) return;

        pagoReserva.setEestadoPago(EestadoPago.PAGADO);
        pagoRepository.save(pagoReserva);
        TicketEntity ticketGuardado = guardarTicket(pagoReserva, monto);
        mercadoPagoService.invalidarPreferenciaPago(pagoReserva.getPreferenceIdMp(), reserva.getFechaCreacion());

        if (reserva.getEstadoReserva() != EReservaEstado.PENDIENTE) {
            log.warn("Llegó el pago online {} de la reserva {} en estado {}: no se confirma. Hay que devolverlo desde Mercado Pago.",
                    paymentIdMP, reserva.getPublicId(), reserva.getEstadoReserva());
            auditoria.marcarParaRevisar(reserva,
                    "Llegó un pago online de $" + monto + " (Mercado Pago " + paymentIdMP + ") con la reserva "
                            + reserva.getEstadoReserva() + ": no se confirma; devolverlo desde Mercado Pago y anular el cobro");
            return;
        }

        reserva.setEstadoReserva(EReservaEstado.CONFIRMADA);
        reserva.setReservado(true);
        reservaRepository.save(reserva);

        DatosReservaEmail datosReserva = DatosReservaEmail.de(reserva);
        DatosTicketEmail datosTicket = DatosTicketEmail.de(ticketGuardado);
        notificador.despuesDelCommit("pago de reserva confirmado",
                () -> emailService.confirmacionPagoReserva(datosReserva, datosTicket));
    }

    private TicketEntity guardarTicket(PagoEntity pago, double monto) {
        return ticketRepository.save(TicketEntity.builder()
                .publicId(UUID.randomUUID())
                .fechaTicket(LocalDateTime.now())
                .total(monto)
                .pagoEntity(pago)
                .build());
    }

    @Transactional(readOnly = true)
    @Override
    public PagoReservaResponseDTO obtenerPagoPorReserva(UUID reservaPublicId) {
        ReservaEntity reserva = reservaRepository.findByPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Reserva no encontrada", reservaPublicId.toString()));

        PagoEntity pago = pagoRepository.findByReservaPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No existe pago para la reserva", reservaPublicId.toString()));

        return PagoReservaResponseDTO.builder()
                .publicId(pago.getPublicId())
                .monto(pago.getMonto())
                .estadoPago(pago.getEestadoPago())
                .fechaPago(pago.getFechaPago())
                .metodoPago(pago.getMetodoPago())
                .descuento(pago.getDescuento())
                .build();
    }

    @Transactional(readOnly = true)
    @Override
    public List<PagoResponseDTO> buscarPagosConFiltros(EestadoPago estado,
                                                       MetodoPago metodo,
                                                       Double montoMin,
                                                       Double montoMax,
                                                       LocalDate fechaDesde,
                                                       LocalDate fechaHasta) {
        PredicateSpecification<PagoEntity> spec =
                PredicateSpecification.allOf(
                        PagoSpecification.estadoIgual(estado),
                        PagoSpecification.metodoPagoIgual(metodo),
                        PagoSpecification.montoMenorOIgual(montoMax),
                        PagoSpecification.montoMayorOIgual(montoMin),
                        PagoSpecification.fechaPagoDesde(fechaDesde),
                        PagoSpecification.fechaPagoHasta(fechaHasta)
                );

        return pagoRepository.findAll(spec)
                .stream()
                .map(pagoMapper::toDTO)
                .toList();
    }

    @Transactional
    @Override
    public void cancelarPagoYReserva(UUID reservaPublicId) {
        ReservaEntity reserva = reservaRepository.findByPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No se puede cancelar. La reserva no existe: " + reservaPublicId, "ReservaEntity"));

        if (reserva.getEstadoReserva() == EReservaEstado.CANCELADA) {
            throw new DatosInvalidoException("La reserva ya se encuentra cancelada en el sistema.", "PedidoEntity");
        }
        if (reserva.getEstadoReserva() == EReservaEstado.RECHAZADA) {
            throw new DatosInvalidoException("No se puede cancelar una reserva que ya fue RECHAZADA.", "PedidoEntity");
        }

        reserva.setEstadoReserva(EReservaEstado.CANCELADA);
        reserva.setReservado(false);
        reservaRepository.save(reserva);

        PagoEntity pago = pagoRepository.findByReservaPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "No se encontró ningún registro de pago para la reserva: " + reservaPublicId, "PagoEntity"));

        if (pago.getEestadoPago() != EestadoPago.RECHAZADO) {
            pago.setEestadoPago(EestadoPago.RECHAZADO);
            pagoRepository.save(pago);
        }
    }
}