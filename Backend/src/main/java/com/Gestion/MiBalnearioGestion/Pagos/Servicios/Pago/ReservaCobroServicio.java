package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroComprobanteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ReservaPresencialDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ReservaPresencialResponseDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IReservaCobroServicio;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosCobroEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReservaCobroServicio implements IReservaCobroServicio {

    // También se puede cobrar una reserva terminada que quedó sin cobrar
    private static final List<EReservaEstado> COBRABLES =
            List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA, EReservaEstado.FINALIZADA);

    // Medios con los que se cobra en el balneario. TARJETA y MERCADO_PAGO pasan por el posnet:
    // el sistema solo registra el medio. El descuento por efectivo se aplica solo a EFECTIVO.
    private static final Map<MetodoPago, String> MEDIOS_COBRO = Map.of(
            MetodoPago.EFECTIVO, "Efectivo",
            MetodoPago.TARJETA, "Tarjeta (posnet)",
            MetodoPago.MERCADO_PAGO, "Mercado Pago (posnet)");

    private final ReservaRepository reservaRepository;
    private final IPagoRepository pagoRepository;
    private final ITicketRepository ticketRepository;
    private final IReservaServicio reservaServicio;
    private final ReservaAuditoriaServicio auditoria;
    private final ActorActual actorActual;
    private final ConfiguracionPagoService configuracionPago;
    private final EmailService emailService;
    private final Notificador notificador;
    private final MercadoPagoService mercadoPagoService;
    private final IPagoADevolverRepository pagoADevolverRepository;

    @Transactional
    @Override
    public CobroComprobanteDTO registrarCobro(UUID reservaPublicId, MetodoPago metodo) {
        // Bloqueada: el cobro y el vencimiento automático no se pisan
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString()));
        return cobrar(reserva, metodo);
    }

    @Transactional(readOnly = true)
    @Override
    public CobroComprobanteDTO obtenerComprobante(UUID reservaPublicId) {
        ReservaEntity reserva = buscar(reservaPublicId);
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (pago == null || pago.getEestadoPago() != EestadoPago.PAGADO) {
            throw new EntidadNoEncontradaException("Esta reserva no tiene un cobro vigente", reservaPublicId.toString());
        }
        TicketEntity ticket = ticketRepository.findByPagoEntityId(pago.getId())
                .orElseThrow(() -> new EntidadNoEncontradaException("No hay comprobante para este cobro", reservaPublicId.toString()));
        return armarComprobante(reserva, pago, ticket);
    }

    @Transactional
    @Override
    public ReservaDTO anularCobro(UUID reservaPublicId, String motivo, boolean devolverDinero) {
        // Bloqueada: la anulación no se pisa con un cobro o un webhook simultáneos
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString()));
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (pago == null || pago.getEestadoPago() != EestadoPago.PAGADO) {
            throw new DatosInvalidoException("Esta reserva no tiene un cobro vigente para anular", "PagoReservaEntity");
        }
        // La reserva sigue como está (confirmada), pero ahora figura sin cobrar
        String medioDevolucion = anularPago(reserva, pago, motivo.trim(), devolverDinero);
        DatosReservaEmail datosReserva = DatosReservaEmail.de(reserva);
        double montoAnulado = pago.getMonto();
        String medio = medioDevolucion;
        notificador.despuesDelCommit("cobro de reserva anulado",
                () -> emailService.cobroAnulado(datosReserva, montoAnulado, medio));
        return reservaServicio.buscarPorPublicId(reservaPublicId);
    }

    @Transactional
    @Override
    public ReservaPresencialResponseDTO crearPresencial(ReservaPresencialDTO dto) {
        ReservaEntity reserva = reservaServicio.crearReservaInicial(ReservaDTO.builder()
                .clientePublicId(dto.clientePublicId())
                .fechaInicio(dto.fechaInicio())
                .fechaFin(dto.fechaFin())
                .modalidad(dto.modalidad())
                .recursosPublicIds(dto.recursosPublicIds())
                .build());

        CobroComprobanteDTO comprobante = null;
        if (dto.cobrarAhora()) {
            comprobante = cobrar(reserva, dto.metodoPago() == null ? MetodoPago.EFECTIVO : dto.metodoPago());
        } else {
            // Quien la carga en el mostrador la confirma en el momento; el cobro queda para después
            reserva.setEstadoReserva(EReservaEstado.CONFIRMADA);
            reserva.setReservado(true);
            reservaRepository.save(reserva);
            auditoria.registrar(reserva, EAccionReserva.CONFIRMADA, null, "Reserva presencial confirmada sin cobro");
            DatosReservaEmail datosReserva = DatosReservaEmail.de(reserva);
            notificador.despuesDelCommit("reserva presencial confirmada",
                    () -> emailService.reservaConfirmada(datosReserva));
        }
        return new ReservaPresencialResponseDTO(reservaServicio.buscarPorPublicId(reserva.getPublicId()), comprobante);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // ver ReservaServicio.bloquearYReleer
    @Override
    public List<ReservaEntity> cancelarConDevolucion(UUID reservaPublicId, String motivo) {
        List<ReservaEntity> reservas = reservaServicio.bloquearConCocheras(reservaPublicId);
        ReservaEntity reserva = reservas.getFirst();
        if (reserva.getEstadoReserva() != EReservaEstado.CONFIRMADA || !estaPagada(reserva)) {
            throw new ConflictoException("La reserva ya no está confirmada y pagada (estado actual: "
                    + reserva.getEstadoReserva() + "). Rechazá la solicitud indicando el motivo");
        }
        if (!reserva.getFechaInicio().isAfter(LocalDate.now())) {
            throw new ConflictoException("La reserva ya empezó. Rechazá la solicitud indicando el motivo");
        }

        // Primero los cobros: al cancelar, un pago ANULADO conserva ese estado (ReservaServicio.marcarCancelada)
        Map<ReservaEntity, String> medios = new IdentityHashMap<>();
        for (ReservaEntity r : reservas) {
            if (estaPagada(r)) medios.put(r, anularPago(r, r.getPagosReservaaa(), motivo, true));
        }
        reservaServicio.marcarCanceladas(reservas, motivo + " (reserva "
                + reserva.getPublicId().toString().substring(0, 8) + ")");

        for (ReservaEntity r : reservas) {
            DatosReservaEmail datos = DatosReservaEmail.de(r);
            String medio = medios.get(r);
            if (medio == null) { // cochera sin cobrar
                notificador.despuesDelCommit("cochera cancelada con su reserva", () -> emailService.cancelacionReserva(datos));
            } else {
                double monto = r.getPagosReservaaa().getMonto();
                notificador.despuesDelCommit("reserva pagada cancelada por solicitud",
                        () -> emailService.cancelacionConDevolucion(datos, monto, medio));
            }
        }
        return reservas;
    }

    // ---- Interno ----

    private static boolean estaPagada(ReservaEntity reserva) {
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        return pago != null && pago.getEestadoPago() == EestadoPago.PAGADO;
    }

    /**
     * Anula el cobro y lo audita. Si hay que devolver el dinero, queda en pagos a devolver (C.6d): se devuelve a mano.
     *
     * @return cómo se devuelve, en palabras del cliente; null si no hay nada para devolver
     */
    private String anularPago(ReservaEntity reserva, PagoReservaEntity pago, String motivo, boolean devolverDinero) {
        pago.setEestadoPago(EestadoPago.ANULADO);
        pagoRepository.save(pago);
        String medioDevolucion = devolverDinero ? registrarCobroADevolver(pago, motivo) : null;
        auditoria.registrar(reserva, EAccionReserva.COBRO_ANULADO, motivo,
                "Se anuló el cobro de $" + pago.getMonto() + (devolverDinero ? " (queda para devolver)" : ""));
        return medioDevolucion;
    }

    /**
     * Deja el cobro anulado para devolver (C.6d), igual que cancelar-pagado de pedidos. Online = el pago tiene id de
     * Mercado Pago (lo pone solo el webhook). Si ese id ya tiene su fila (pago online anulado y devuelto antes, y
     * después cobrado de nuevo en el mostrador reutilizando el mismo registro), el cobro actual es del mostrador:
     * la fila va sin id y se devuelve por el mismo medio.
     *
     * @return cómo se devuelve, en palabras del cliente ("por Mercado Pago" o "en el balneario"), para el mail
     */
    private String registrarCobroADevolver(PagoReservaEntity pago, String motivo) {
        String paymentId = pago.getPaymentIdMp();
        if (paymentId != null && pagoADevolverRepository.existsByPaymentIdMp(paymentId)) {
            log.warn("El pago {} de Mercado Pago ya tiene su fila a devolver: el cobro anulado se toma como del mostrador.", paymentId);
            paymentId = null;
        }
        boolean online = paymentId != null;
        String usuario = actorActual.obtener().usuario();
        String detalle = "Cobro de reserva anulado por " + usuario + ". Motivo: " + motivo
                + ". Cobrado con " + pago.getMetodoPago() + (online ? " online" : " en el balneario")
                + " ($" + pago.getMonto() + "): "
                + (online ? "devolverlo desde Mercado Pago" : "devolverlo por el mismo medio (caja o posnet)");
        pagoADevolverRepository.save(PagoADevolverEntity.builder()
                .paymentIdMp(paymentId)
                .pago(pago)
                .monto(BigDecimal.valueOf(pago.getMonto()))
                .moneda("ARS")
                .metodoPago(pago.getMetodoPago())
                .motivo(EMotivoDevolucion.COBRO_RESERVA_ANULADO)
                .detalle(detalle.length() > 500 ? detalle.substring(0, 500) : detalle)
                .fechaRegistro(LocalDateTime.now())
                .build());
        return online ? "por Mercado Pago" : "en el balneario";
    }

    private CobroComprobanteDTO cobrar(ReservaEntity reserva, MetodoPago metodo) {
        if (metodo == null || !MEDIOS_COBRO.containsKey(metodo)) {
            throw new DatosInvalidoException("En el balneario se cobra en efectivo, con tarjeta o con Mercado Pago (posnet)", "PagoReservaEntity");
        }
        if (!COBRABLES.contains(reserva.getEstadoReserva())) {
            throw new DatosInvalidoException("No se puede cobrar una reserva en estado " + reserva.getEstadoReserva(), "ReservaEntity");
        }
        PagoReservaEntity existente = reserva.getPagosReservaaa();
        if (existente != null && existente.getEestadoPago() == EestadoPago.PAGADO) {
            throw new DatosInvalidoException("Esta reserva ya está cobrada", "PagoReservaEntity");
        }
        if (existente != null && existente.getEestadoPago() == EestadoPago.EN_PROCESO) {
            throw new EntidadExistenteException("La reserva tiene un pago EN_PROCESO en Mercado Pago. "
                    + "Esperá a que se resuelva antes de cobrarla", "PagoReservaEntity");
        }
        if (existente != null && existente.getPreferenceIdMp() != null) {
            // Se cobra acá: el cliente ya no tiene que poder pagar el link online.
            // Si la invalidación falla, MercadoPagoService lo registra y el cobro sigue;
            // un pago posterior por el link queda marcado para devolver (webhook).
            mercadoPagoService.invalidarPreferenciaPago(existente.getPreferenceIdMp(), reserva.getFechaCreacion());
        }

        ActorActual.Actor actor = actorActual.obtener();
        double descuento = metodo == MetodoPago.EFECTIVO ? configuracionPago.obtener().getDescuentoEfectivo() : 0.0;
        double monto = Math.round(reserva.getMontoTotal() * (1 - descuento / 100.0) * 100.0) / 100.0;
        LocalDateTime ahora = LocalDateTime.now();

        // Una reserva tiene un solo registro de pago: si hubo un cobro anulado antes, se vuelve a usar
        PagoReservaEntity pago = existente != null
                ? existente
                : PagoReservaEntity.builder().publicId(UUID.randomUUID()).reserva(reserva).build();
        pago.setMonto(monto);
        pago.setEestadoPago(EestadoPago.PAGADO);
        pago.setFechaPago(ahora.toLocalDate());
        pago.setMetodoPago(metodo);
        pago.setDescuento(descuento);
        pago.setCobradoPor(actor.usuario());
        pago.setFechaHoraCobro(ahora);
        PagoReservaEntity guardado = pagoRepository.save(pago);
        reserva.setPagosReservaaa(guardado);

        // Un cobro confirma la reserva si estaba pendiente
        boolean seConfirma = reserva.getEstadoReserva() == EReservaEstado.PENDIENTE;
        if (seConfirma) reserva.setEstadoReserva(EReservaEstado.CONFIRMADA);
        reserva.setReservado(true);
        reservaRepository.save(reserva);

        // Un pago tiene un solo ticket: si ya existía (cobro anulado y vuelto a cobrar), se actualiza
        TicketEntity ticket = ticketRepository.findByPagoEntityId(guardado.getId())
                .orElseGet(() -> TicketEntity.builder().publicId(UUID.randomUUID()).pagoEntity(guardado).build());
        ticket.setFechaTicket(ahora);
        ticket.setTotal(monto);
        ticket.setEmpleado(actor.empleado());
        ticketRepository.save(ticket);

        if (seConfirma) {
            auditoria.registrar(reserva, EAccionReserva.CONFIRMADA, null, "Confirmada al registrar el cobro");
        }
        auditoria.registrar(reserva, EAccionReserva.COBRO_REGISTRADO, null,
                MEDIOS_COBRO.get(metodo) + ": $" + monto + (descuento > 0 ? " (con " + descuento + " % de descuento)" : ""));
        DatosReservaEmail datosReserva = DatosReservaEmail.de(reserva);
        DatosCobroEmail datosCobro = new DatosCobroEmail(
                ticket.getPublicId(), ahora, reserva.getMontoTotal(), descuento, monto, MEDIOS_COBRO.get(metodo), seConfirma);
        notificador.despuesDelCommit("cobro de reserva registrado",
                () -> emailService.cobroRegistrado(datosReserva, datosCobro));
        return armarComprobante(reserva, guardado, ticket);
    }

    private CobroComprobanteDTO armarComprobante(ReservaEntity reserva, PagoReservaEntity pago, TicketEntity ticket) {
        ReservaDTO r = reservaServicio.buscarPorPublicId(reserva.getPublicId());
        double subtotal = reserva.getMontoTotal();
        double descuentoMonto = Math.round((subtotal - pago.getMonto()) * 100.0) / 100.0;
        String empleado = ticket.getEmpleado() == null
                ? null
                : ticket.getEmpleado().getNombre() + " " + ticket.getEmpleado().getApellido();
        return new CobroComprobanteDTO(
                ticket.getPublicId(), reserva.getPublicId(), ticket.getFechaTicket(),
                r.getClienteNombre(), r.getClienteDni(), r.getRecursosDetalle(),
                reserva.getFechaInicio(), reserva.getFechaFin(), reserva.getModalidad(),
                subtotal, pago.getDescuento(), descuentoMonto, pago.getMonto(),
                pago.getMetodoPago(), pago.getCobradoPor(), empleado);
    }

    private ReservaEntity buscar(UUID publicId) {
        return reservaRepository.findByPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", publicId.toString()));
    }
}