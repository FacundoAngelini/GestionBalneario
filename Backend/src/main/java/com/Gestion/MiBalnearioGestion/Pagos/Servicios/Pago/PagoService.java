package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoReservaMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Specification.PagoSpecification;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosTicketEmail;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPedidoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPagoADevolverEmail;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


@Service
@RequiredArgsConstructor
@Slf4j
public class PagoService implements IPagoService {
    private static final String MONEDA = "ARS";
    private static final BigDecimal TOLERANCIA_MONTO = new BigDecimal("0.01");
    /** Responsable de los cobros online de reservas: no hay empleado, cobra Mercado Pago. */
    static final String COBRADO_POR_ONLINE = "Mercado Pago (online)";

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
    private final IPagoADevolverRepository pagoADevolverRepository;
    private final EmpleadosRepositorio empleadosRepositorio;

    @Transactional(readOnly = true)
    @Override
    public PagoDTO obtenerPagoPorPedido(UUID pedidoPublicId) {
        // Todos los pedidos (mesa incluida) son PedidoLugarEntity: su pago es PagoPedidoLugarEntity
        PagoEntity pago = pagoRepository.findPagoPorPedidoLugar(pedidoPublicId)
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
        // El webhook no valida la firma: nunca se confía en su contenido, siempre se consulta el pago a la API
        procesarPagoConsultado(mercadoPagoService.consultarPago(paymentIdMP));
    }

    /**
     * Procesa un pago ya consultado a Mercado Pago. Separado de la consulta a la API para poder probarlo.
     * Corre dentro de la transacción de procesarNotificacionPago.
     * <ol>
     *   <li>Solo se registran pagos aprobados.</li>
     *   <li>Idempotencia: un id de Mercado Pago ya registrado (en un pago o como "a devolver") se ignora.</li>
     *   <li>La referencia externa tiene que ser un pago online (con preferencia) de una reserva o de un pedido.</li>
     *   <li>Un segundo pago distinto, o un monto o moneda que no coinciden, se registra "a devolver"
     *       sin cambiar el estado de la reserva ni del pedido.</li>
     * </ol>
     */
    void procesarPagoConsultado(MercadoPagoService.PagoMP pagoMP) {
        String paymentId = pagoMP.id();
        if (!pagoMP.aprobado()) {
            log.info("Pago {} de Mercado Pago en estado {}: no se registra.", paymentId, pagoMP.estado());
            return;
        }
        if (yaProcesado(paymentId)) {
            log.info("Mercado Pago avisó otra vez el pago {}: ya estaba procesado, se ignora.", paymentId);
            return;
        }

        PagoEntity pago = buscarPagoOnline(pagoMP.referenciaExterna()).orElse(null);
        if (pago == null) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") con la referencia '" + pagoMP.referenciaExterna()
                    + "', que no corresponde a un pago online de una reserva o de un pedido: devolverlo desde Mercado Pago";
            log.warn(detalle);
            registrarADevolver(pagoMP, null, EMotivoDevolucion.REFERENCIA_NO_COINCIDE, detalle);
            return;
        }

        if (pago instanceof PagoReservaEntity pagoReserva) {
            registrarPagoDeReserva(pagoReserva, pagoMP);
        } else if (pago instanceof PagoPedidoLugarEntity pagoPedido) {
            registrarPagoDePedido(pagoPedido, pagoMP);
        }
    }

    private boolean yaProcesado(String paymentId) {
        return pagoRepository.existsByPaymentIdMp(paymentId) || pagoADevolverRepository.existsByPaymentIdMp(paymentId);
    }

    /** Pago local de la referencia externa, solo si es el pago online (con preferencia) de una reserva o de un pedido. */
    private Optional<PagoEntity> buscarPagoOnline(String referenciaExterna) {
        if (referenciaExterna == null) return Optional.empty();
        UUID publicId;
        try {
            publicId = UUID.fromString(referenciaExterna);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return pagoRepository.findByPublicId(publicId)
                .filter(p -> (p instanceof PagoReservaEntity r && r.getPreferenceIdMp() != null)
                        || (p instanceof PagoPedidoLugarEntity l && l.getPreferenceIdMp() != null));
    }

    /**
     * Pago online aprobado de una reserva. La reserva se relee bloqueada (el cobro en el mostrador, el rechazo y
     * el vencimiento también la bloquean). Solo se confirma si sigue PENDIENTE: una reserva cancelada, vencida o
     * rechazada no revive, porque su recurso pudo haberse reservado de nuevo. En ese caso el pago no se aplica
     * (sin cobro ni ticket): queda "a devolver" (PAGO_TARDIO), la reserva para revisar y se avisa al gerente.
     * Un segundo pago o un monto que no coincide tampoco se aplican: quedan "a devolver" y la reserva para revisar.
     */
    private void registrarPagoDeReserva(PagoReservaEntity pagoReserva, MercadoPagoService.PagoMP pagoMP) {
        String paymentId = pagoMP.id();
        ReservaEntity reserva = pagoReserva.getReserva();
        entityManager.refresh(reserva, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(pagoReserva);

        // Otro aviso del mismo pago pudo registrarse mientras se esperaba el bloqueo
        if (paymentId.equals(pagoReserva.getPaymentIdMp())) return;

        if (pagoReserva.getEestadoPago() == EestadoPago.PAGADO) {
            // Ya estaba pagada: online con otro id, o cobrada en el mostrador mientras el cliente pagaba online
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") con la reserva ya cobrada: devolverlo desde Mercado Pago";
            log.warn("Segundo pago {} de la reserva {}: queda para devolver.", paymentId, reserva.getPublicId());
            registrarADevolver(pagoMP, pagoReserva, EMotivoDevolucion.SEGUNDO_PAGO, detalle);
            auditoria.marcarParaRevisar(reserva, detalle);
            return;
        }
        if (reserva.getEstadoReserva() != EReservaEstado.PENDIENTE) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") con la reserva " + reserva.getEstadoReserva() + ": no se confirma; devolverlo desde Mercado Pago";
            log.warn("Llegó el pago online {} de la reserva {} en estado {}: no se confirma, queda para devolver.",
                    paymentId, reserva.getPublicId(), reserva.getEstadoReserva());
            registrarADevolver(pagoMP, pagoReserva, EMotivoDevolucion.PAGO_TARDIO, detalle);
            auditoria.marcarParaRevisar(reserva, detalle);
            avisarPagoTardioAGerentes(pagoMP, "Reserva", reserva.getPublicId(),
                    String.valueOf(reserva.getEstadoReserva()), reserva.getCliente());
            return;
        }
        if (!coincideMonto(pagoMP, reserva.getMontoTotal())) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") que no coincide con el total de la reserva ($" + reserva.getMontoTotal() + " " + MONEDA
                    + "): no se aplica; devolverlo desde Mercado Pago";
            log.warn("El pago {} no coincide con el total de la reserva {}: queda para devolver.", paymentId, reserva.getPublicId());
            registrarADevolver(pagoMP, pagoReserva, EMotivoDevolucion.MONTO_NO_COINCIDE, detalle);
            auditoria.marcarParaRevisar(reserva, detalle);
            return;
        }
        if (ticketRepository.existsByPagoEntityId(pagoReserva.getId())) return;

        double monto = pagoMP.monto().doubleValue();
        pagoReserva.setEestadoPago(EestadoPago.PAGADO);
        pagoReserva.setPaymentIdMp(paymentId);
        // Cobro online aplicado: hora y responsable del cobro
        pagoReserva.setFechaHoraCobro(LocalDateTime.now());
        pagoReserva.setCobradoPor(COBRADO_POR_ONLINE);
        pagoRepository.save(pagoReserva);
        TicketEntity ticketGuardado = guardarTicket(pagoReserva, monto);
        mercadoPagoService.invalidarPreferenciaPago(pagoReserva.getPreferenceIdMp(), reserva.getFechaCreacion());

        reserva.setEstadoReserva(EReservaEstado.CONFIRMADA);
        reserva.setReservado(true);
        reservaRepository.save(reserva);

        DatosReservaEmail datosReserva = DatosReservaEmail.de(reserva);
        DatosTicketEmail datosTicket = DatosTicketEmail.de(ticketGuardado);
        notificador.despuesDelCommit("pago de reserva confirmado",
                () -> emailService.confirmacionPagoReserva(datosReserva, datosTicket));
    }

    /**
     * Pago online aprobado de un pedido. El pedido se relee bloqueado (el cobro en efectivo y el vencimiento
     * también lo bloquean). Solo se confirma si sigue PENDIENTE_PAGO: un pedido cancelado (por ejemplo, por el
     * scheduler a los 10 minutos) no revive; el pago queda "a devolver" (PAGO_TARDIO) y se avisa al gerente.
     * Un segundo pago o un monto que no coincide tampoco se aplican: quedan "a devolver".
     */
    private void registrarPagoDePedido(PagoPedidoLugarEntity pagoPedido, MercadoPagoService.PagoMP pagoMP) {
        String paymentId = pagoMP.id();
        PedidoLugarEntity pedido = pagoPedido.getPedido();
        entityManager.refresh(pedido, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(pagoPedido);

        if (paymentId.equals(pagoPedido.getPaymentIdMp())) return;

        if (pagoPedido.getEestadoPago() == EestadoPago.PAGADO) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") con el pedido ya cobrado: devolverlo desde Mercado Pago";
            log.warn("Segundo pago {} del pedido {}: queda para devolver.", paymentId, pedido.getPublicId());
            registrarADevolver(pagoMP, pagoPedido, EMotivoDevolucion.SEGUNDO_PAGO, detalle);
            return;
        }
        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") con el pedido " + pedido.getEstadoPedido() + ": no se confirma; devolverlo desde Mercado Pago";
            log.warn("Llegó el pago online {} del pedido {} en estado {}: no se confirma, queda para devolver.",
                    paymentId, pedido.getPublicId(), pedido.getEstadoPedido());
            registrarADevolver(pagoMP, pagoPedido, EMotivoDevolucion.PAGO_TARDIO, detalle);
            avisarPagoTardioAGerentes(pagoMP, "Pedido", pedido.getPublicId(),
                    String.valueOf(pedido.getEstadoPedido()), pedido.getCliente());
            return;
        }
        if (!coincideMonto(pagoMP, pagoPedido.getMonto())) {
            String detalle = "Llegó un pago online de " + importe(pagoMP) + " (Mercado Pago " + paymentId
                    + ") que no coincide con el total del pedido ($" + pagoPedido.getMonto() + " " + MONEDA
                    + "): no se aplica; devolverlo desde Mercado Pago";
            log.warn("El pago {} no coincide con el total del pedido {}: queda para devolver.", paymentId, pedido.getPublicId());
            registrarADevolver(pagoMP, pagoPedido, EMotivoDevolucion.MONTO_NO_COINCIDE, detalle);
            return;
        }
        if (ticketRepository.existsByPagoEntityId(pagoPedido.getId())) return;

        pagoPedido.setEestadoPago(EestadoPago.PAGADO);
        pagoPedido.setPaymentIdMp(paymentId);
        pagoRepository.save(pagoPedido);
        TicketEntity ticketGuardado = guardarTicket(pagoPedido, pagoMP.monto().doubleValue());

        // El link de pago ya cumplió su función: se invalida para que no se pueda pagar dos veces
        mercadoPagoService.invalidarPreferenciaPago(pagoPedido.getPreferenceIdMp(), pedido.getFechaCreacion());

        pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
        pedidoRepository.save(pedido);

        DatosPedidoEmail datosPedido = DatosPedidoEmail.de(pedido);
        DatosTicketEmail datosTicket = DatosTicketEmail.de(ticketGuardado);
        notificador.despuesDelCommit("pago de pedido confirmado",
                () -> emailService.confirmacionPagoPedido(datosPedido, datosTicket));
    }

    /** Monto con margen de un centavo y moneda en pesos. Un monto que Mercado Pago no informa no coincide. */
    private static boolean coincideMonto(MercadoPagoService.PagoMP pagoMP, double esperado) {
        if (pagoMP.monto() == null || !MONEDA.equals(pagoMP.moneda())) return false;
        return pagoMP.monto().subtract(BigDecimal.valueOf(esperado)).abs().compareTo(TOLERANCIA_MONTO) <= 0;
    }

    private static String importe(MercadoPagoService.PagoMP pagoMP) {
        return "$" + pagoMP.monto() + " " + pagoMP.moneda();
    }

    private void registrarADevolver(MercadoPagoService.PagoMP pagoMP, PagoEntity pago, EMotivoDevolucion motivo, String detalle) {
        pagoADevolverRepository.save(PagoADevolverEntity.builder()
                .paymentIdMp(pagoMP.id())
                .pago(pago)
                .monto(pagoMP.monto())
                .moneda(pagoMP.moneda())
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .motivo(motivo)
                .detalle(detalle.length() > 500 ? detalle.substring(0, 500) : detalle)
                .fechaRegistro(LocalDateTime.now())
                .build());
    }

    /**
     * Mail a los gerentes activos por un pago tardío, después del commit. Los datos se arman acá, dentro de la
     * transacción. Sin gerentes con email, solo queda el aviso en el log (el pago igual quedó "a devolver").
     */
    private void avisarPagoTardioAGerentes(MercadoPagoService.PagoMP pagoMP, String operacion, UUID codigo,
                                           String estado, ClienteEntity cliente) {
        List<String> destinatarios = empleadosRepositorio
                .findByRol_TipoRolAndEstadoEmpleado(EtipoRol.GERENTE, EEstadoEmpleado.ACTIVO).stream()
                .map(EmpleadoEntity::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();
        if (destinatarios.isEmpty()) {
            log.warn("No hay gerentes activos con email: el pago tardío {} ({} {}) no se avisó por mail.",
                    pagoMP.id(), operacion, codigo);
            return;
        }
        DatosPagoADevolverEmail datos = new DatosPagoADevolverEmail(
                operacion,
                codigo,
                estado,
                cliente == null ? "Sin cliente" : cliente.getNombre(),
                cliente == null ? "-" : cliente.getEmail(),
                pagoMP.monto(),
                pagoMP.moneda(),
                pagoMP.id(),
                LocalDateTime.now());
        notificador.despuesDelCommit("pago tardío a devolver",
                () -> emailService.pagoTardioADevolver(datos, destinatarios));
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