package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.SolicitudClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.*;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.Gestion.MiBalnearioGestion.Recursos.Exception.RecursoOcupadoException;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.*;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EAccionReserva;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Exception.ReservaException;
import com.Gestion.MiBalnearioGestion.Reservas.Mapper.ReservaMapper;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Usuarios.Exception.CuentaNoEncontradaException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.ETipoRecurso;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservaServicio implements IReservaServicio{

    private final ReservaRepository reservaRepository;
    private final ClientesRepository clienteRepository;
    private final RecursoRepositorio recursoRepositorio;
    private final IPagoRepository ipagoRepository;
    private final ReservaMapper reservaMapper;
    private final MercadoPagoService mercadoPagoService;
    private final TemporadaValidator temporadaValidator;
    private final EmailService emailService;
    private final IPagoRepository pagoRepository;
    private final ReservaAuditoriaServicio auditoria;
    /** Anticipación mínima para que un cliente cancele (se cuenta desde las 00:00 del primer día). */
    public static final long HORAS_ANTICIPACION_CANCELACION = 48;
    /** Plazo para pagar online una reserva (ADR 0001): preferencia de Mercado Pago, scheduler y mail. */
    public static final int MINUTOS_PAGO_ONLINE = 15;
    /** Pagar en el balneario solo se permite si la reserva empieza dentro de estos días (ADR 0007). */
    public static final int DIAS_ANTICIPACION_PAGO_EN_BALNEARIO = 2;
    private static final List<EReservaEstado> ESTADOS_ACTIVOS =
            List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA);
    private final Notificador notificador;
    private final EntityManager entityManager;
    private final SolicitudClienteRepository solicitudRepository;

    @Transactional
    @Override
    public ReservaEntity crearReservaInicial(ReservaDTO dto) {

        if (dto.getRecursosPublicIds() == null || dto.getRecursosPublicIds().isEmpty()) {
            throw new DatosInvalidoException("La reserva debe incluir al menos un recurso", "ReservaEntity");
        }
        // Sin repetidos (un recurso no se cobra dos veces). Y, antes de leer cualquier otra cosa, se bloquean los recursos.
        List<UUID> idsRecursos = dto.getRecursosPublicIds().stream().distinct().toList();
        recursoRepositorio.bloquearPorPublicIds(idsRecursos);
        
        ClienteEntity cliente = clienteRepository.findByPublicId(dto.getClientePublicId())
                .orElseThrow(() -> new CuentaNoEncontradaException("Cliente no encontrado"+ dto.getClientePublicId().toString(), "ClienteEntity"));

        if (!cliente.isEstado()) {
            throw new ReservaException("La cuenta del cliente está desactivada", "ClienteEntity");
        }

        EModalidad modalidad = dto.getModalidad();
        LocalDate fechaInicio = dto.getFechaInicio();
        LocalDate fechaFin = calcularFechaFin(modalidad, fechaInicio, dto.getFechaFin());

        if (fechaFin.isBefore(fechaInicio)) {
            throw new DatosInvalidoException("La fecha de fin no puede ser anterior a la de inicio", "ReservaEntity");
        }
        if (fechaInicio.isBefore(LocalDate.now())) {
            throw new ReservaException("No se pueden realizar reservas para fechas pasadas", "ReservaEntity");
        }
        temporadaValidator.validarFechasEnTemporada(fechaInicio, fechaFin);

        long diasEstadia = ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1;
        double montoTotal = 0.0;
        List<RecursoEntity> recursosEntities = new ArrayList<>();
        List<EReservaEstado> estadosConflictivos = List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA);

        for (UUID recursoId : idsRecursos) {
            if (reservaRepository.isRecursoOcupadoEnFechas(recursoId, fechaInicio, fechaFin, estadosConflictivos)) {
                throw new RecursoOcupadoException("El recurso con ID " + recursoId + " ya esta ocupado", "RecursoEntity");
            }
            RecursoEntity recurso = recursoRepositorio.findByPublicIdWithPrecios(recursoId)
                    .orElseThrow(() -> new EntidadNoEncontradaException("Recurso no encontrado", recursoId.toString()));

            if (!recurso.isEsReservable()) {
                throw new RecursoOcupadoException("El recurso " + recurso.getNombre() + " esta desactivado", "RecursoEntity");
            }
            double precio = obtenerPrecioVigente(recurso, fechaInicio, fechaFin, modalidad);
            montoTotal += (modalidad == EModalidad.DIA) ? precio * diasEstadia : precio;
            recursosEntities.add(recurso);
        }
        validarReglaCochera(cliente, recursosEntities, fechaInicio, fechaFin);

        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(UUID.randomUUID())
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(fechaFin)
                .reservado(false)
                .estadoReserva(EReservaEstado.PENDIENTE)
                .montoTotal(montoTotal)
                .cliente(cliente)
                .recursos(recursosEntities)
                .fechaCreacion(LocalDateTime.now())
                .modalidad(modalidad)
                .build();
        ReservaEntity guardada = reservaRepository.save(reserva);
        auditoria.registrar(guardada, EAccionReserva.CREADA, null,
                modalidad + " del " + fechaInicio + " al " + fechaFin + " por $" + montoTotal);
        return guardada;
    }

    @Transactional
    @Override
    public CheckoutResponseDTO crearReservaYGenerarCheckout(ReservaDTO dto) {
        ReservaEntity reserva = this.crearReservaInicial(dto);

        PagoReservaEntity pagoReserva = PagoReservaEntity.builder()
                .monto(reserva.getMontoTotal())
                .eestadoPago(EestadoPago.PENDIENTE)
                .fechaPago(LocalDate.now())
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .descuento(0.0)
                .reserva(reserva)
                .build();

        PagoReservaEntity pagoGuardado = ipagoRepository.save(pagoReserva);
        reserva.setPagosReservaaa(pagoGuardado);
        reservaRepository.save(reserva);

        MercadoPagoService.PreferenciaMP preferencia = mercadoPagoService.crearPreferenciaPago(
                pagoGuardado.getPublicId(),
                reserva.getMontoTotal(),
                "Reserva Balneario - Codigo: " + reserva.getPublicId().toString().substring(0, 8),
                MINUTOS_PAGO_ONLINE, MercadoPagoService.OperacionPago.RESERVA, reserva.getPublicId());
        pagoGuardado.setPreferenceIdMp(preferencia.preferenceId());
        ipagoRepository.save(pagoGuardado);

        String urlMp = preferencia.initPoint();

        DatosReservaEmail datosEmail = DatosReservaEmail.de(reserva);
        notificador.despuesDelCommit("reserva pendiente de pago",
                () -> emailService.confirmacionReserva(datosEmail, urlMp));

        return CheckoutResponseDTO.builder()
                .reservaPublicId(reserva.getPublicId())
                .pagoPublicId(pagoGuardado.getPublicId())
                .urlMercadoPago(urlMp)
                .montoTotal(reserva.getMontoTotal())
                .mensaje("Preferencia de pago creada con exito. Complete el pago en el enlace adjunto.")
                .build();
    }


    @Transactional(readOnly = true)
    @Override
    public ReservaDTO buscarPorPublicId(UUID publicId) {
        ReservaEntity reserva = reservaRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ReservaException("La reserva especificada no existe.", publicId.toString()));
        return aDTO(reserva);
    }


    @Transactional(readOnly = true)
    @Override
    public List<ReservaDTO> listarReservasConFiltros(EReservaEstado estado,
                                                     LocalDate fechaDesde,
                                                     LocalDate fechaHasta,
                                                     UUID clientePublicId){
        PredicateSpecification<ReservaEntity> spec=
                PredicateSpecification.allOf(
                        ReservaSpecification.estadoIgual(estado),
                        ReservaSpecification.fechaInicioDesde(fechaDesde),
                        ReservaSpecification.fechaFinHasta(fechaHasta),
                        ReservaSpecification.clientePublicIdIgual(clientePublicId)
                );
        List<ReservaEntity> reservas = reservaRepository.findAll(spec);
        Map<Long, SolicitudClienteEntity> solicitudes = solicitudesDeCancelacion(reservas);
        return reservas.stream()
                .map(r -> aDTO(r, solicitudes))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // ver bloquearYReleer
    @Override
    public void cancelarReservaPorExpiracion(UUID publicId) {
        // Se relee bloqueada: si mientras corría el scheduler se cobró o se pagó, no se toca.
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Reserva no encontrada " + publicId.toString(), "ReservaEntity"));
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (reserva.getEstadoReserva() != EReservaEstado.PENDIENTE
                || (pago != null && pago.getEestadoPago() == EestadoPago.PAGADO)) {
            log.info("La reserva {} ya se cobró o dejó de estar pendiente (estado {}): no se vence", publicId, reserva.getEstadoReserva());
            return;
        }

        if (pago != null && pago.getPreferenceIdMp() != null) {
            try {
                mercadoPagoService.invalidarPreferenciaPago(
                        pago.getPreferenceIdMp(),
                        reserva.getFechaCreacion()
                );
            } catch (Exception e) {
                log.error("Fallo al invalidar preferencia en MercadoPago", e);
            }
        }
        // Sin pago online = se pagaba en el balneario y el cliente no se presentó el día de inicio: VENCIDA.
        // Con pago online = no pagó dentro del plazo: CANCELADA.
        reserva.setEstadoReserva(pago == null ? EReservaEstado.VENCIDA : EReservaEstado.CANCELADA);
        reserva.setReservado(false);
        if (pago != null) {
            pago.setEestadoPago(EestadoPago.RECHAZADO);
            ipagoRepository.save(pago);
        }

        reservaRepository.save(reserva);
        cancelarCocherasPorVencimiento(reserva);
        auditoria.registrar(reserva, pago == null ? EAccionReserva.VENCIDA : EAccionReserva.CANCELADA, null,
                pago == null
                        ? "Terminó el día de inicio sin que el cliente se presentara a pagar"
                        : "No se pagó online dentro de los " + MINUTOS_PAGO_ONLINE + " minutos");
        DatosReservaEmail datosEmail = DatosReservaEmail.de(reserva);
        notificador.despuesDelCommit("reserva vencida",
                () -> emailService.reservaVencida(datosEmail));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // ver bloquearYReleer
    @Override
    public void cancelarReservaPorPersonal(UUID reservaPublicId, boolean cancelarCocherasAsociadas) {
        // Bloqueada: si se está cobrando o llega el webhook, espera y valida sobre lo que dejaron
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No se puede cancelar. La reserva no existe" +
                        reservaPublicId.toString(),"ReservaEntity"));

        if (!ESTADOS_ACTIVOS.contains(reserva.getEstadoReserva())) {
            throw new DatosInvalidoException("Solo se pueden cancelar reservas pendientes o confirmadas. Estado actual: "
                    + reserva.getEstadoReserva(), "ReservaEntity");
        }
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (pago != null && pago.getEestadoPago() == EestadoPago.PAGADO) {
            throw new DatosInvalidoException("La reserva está cobrada. Primero anulá el cobro (con el motivo, "
                    + "por ejemplo un reembolso) y después cancelala", "ReservaEntity");
        }
        resolverCocherasDependientes(reserva, cancelarCocherasAsociadas);
        marcarCancelada(reserva, "Cancelada por el personal");

        DatosReservaEmail datosEmail = DatosReservaEmail.de(reserva);
        notificador.despuesDelCommit("reserva cancelada por el personal",
                () -> emailService.cancelacionReserva(datosEmail));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // ver bloquearYReleer
    @Override
    public void cancelarReservaConAnticipacion(CancelarReservaDTO dto) {
        // Bloqueada, igual que en cancelarReservaPorPersonal
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(dto.getPublicId())
                .orElseThrow(() -> new EntidadNoEncontradaException("No se puede cancelar. La reserva no existe"+
                        dto.getPublicId().toString(),"ReservaEntity"));

        if (!reserva.getCliente().getPublicId().equals(dto.getClientePublicId())) {
            throw new DatosInvalidoException("Acceso denegado. Esta reserva no pertenece al cliente informado", "ReservaEntity");
        }

        if (!ESTADOS_ACTIVOS.contains(reserva.getEstadoReserva())) {
            throw new DatosInvalidoException("Solo se pueden cancelar reservas pendientes o confirmadas. Estado actual: "
                    + reserva.getEstadoReserva(), "ReservaEntity");
        }

        if (reserva.getPagosReservaaa() != null &&
                reserva.getPagosReservaaa().getEestadoPago() == EestadoPago.PAGADO) {
            throw new DatosInvalidoException("No se puede cancelar una reserva ya pagada. Contacte al administrador para gestionar el reembolso", "ReservaEntity");
        }

        // 1. Validar plazo de anticipación
        if (!enPlazoParaCancelar(reserva.getFechaInicio(), LocalDateTime.now())) {
            throw new DatosInvalidoException("Plazo vencido. Las cancelaciones deben hacerse con al menos "
                    + HORAS_ANTICIPACION_CANCELACION + " horas de anticipación", "ReservaEntity");
        }

        // 2. Antes de tocar nada (y antes de avisar a Mercado Pago): resolver cocheras
        resolverCocherasDependientes(reserva, Boolean.TRUE.equals(dto.getCancelarCocherasAsociadas()));

        // 3. El link de Mercado Pago, si lo hay, se invalida dentro de marcarCancelada
        // 4. Notificar por email
        // 4. Se conserva el historial: la reserva queda CANCELADA en vez de borrarse
        marcarCancelada(reserva, "Cancelada por el cliente");

        // 5. Notificar por email (los datos se arman ahora, con el estado ya CANCELADA)
        DatosReservaEmail datosEmail = DatosReservaEmail.de(reserva);
        notificador.despuesDelCommit("reserva cancelada por el cliente",
                () -> emailService.cancelacionReserva(datosEmail));
    }

    /** El cliente cancela, o pide cancelar, hasta 48 horas antes de las 00:00 del día de inicio (justo en el límite, puede). */
    public static boolean enPlazoParaCancelar(LocalDate fechaInicio, LocalDateTime ahora) {
        return !ahora.isAfter(fechaInicio.atStartOfDay().minusHours(HORAS_ANTICIPACION_CANCELACION));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // ver bloquearYReleer
    @Override
    public List<ReservaEntity> bloquearConCocheras(UUID reservaPublicId) {
        ReservaEntity reserva = reservaRepository.findByPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString()));
        List<ReservaEntity> bloqueadas = new ArrayList<>();
        bloquearConPago(reserva);
        bloqueadas.add(reserva);
        for (ReservaEntity cochera : enOrdenDeBloqueo(cocherasQueQuedanSinAlojamiento(reserva))) {
            bloquearConPago(cochera);
            // Otra operación la cerró mientras tanto: no hay nada que cancelar
            if (ESTADOS_ACTIVOS.contains(cochera.getEstadoReserva())) bloqueadas.add(cochera);
        }
        return bloqueadas;
    }

    /** Como bloquearYReleer, pero deja en la reserva el pago que se acaba de crear. */
    private void bloquearConPago(ReservaEntity reserva) {
        PagoReservaEntity pago = bloquearYReleer(reserva);
        if (reserva.getPagosReservaaa() == null) reserva.setPagosReservaaa(pago);
    }

    @Transactional
    @Override
    public void marcarCanceladas(List<ReservaEntity> reservas, String detalle) {
        reservas.forEach(reserva -> marcarCancelada(reserva, detalle));
    }

    @Transactional(readOnly = true)
    @Override
    public List<ReservaDTO> listarCocherasDependientes(UUID reservaPublicId) {
        ReservaEntity reserva = reservaRepository.findByPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString()));
        return cocherasQueQuedanSinAlojamiento(reserva).stream().map(this::aDTO).toList();
    }

    /** Reservas que SOLO tienen cochera y quedarían sin carpa/sombrilla que las cubra si se cancela 'reserva'. */
    private List<ReservaEntity> cocherasQueQuedanSinAlojamiento(ReservaEntity reserva) {
        boolean daAlojamiento = reserva.getRecursos().stream().anyMatch(this::esCarpaOSombrilla);
        if (!daAlojamiento) return List.of();

        UUID clienteId = reserva.getCliente().getPublicId();
        return reservaRepository.cocherasDelClienteEnRango(
                        clienteId, reserva.getFechaInicio(), reserva.getFechaFin(), ESTADOS_ACTIVOS, reserva.getPublicId())
                .stream()
                // Una cochera que viaja junto a su propia carpa no depende de esta reserva.
                .filter(c -> c.getRecursos().stream().allMatch(r -> Hibernate.unproxy(r) instanceof CocheraEntity))
                // Y solo cuenta si ninguna OTRA carpa/sombrilla activa la sigue cubriendo.
                .filter(c -> !reservaRepository.clienteTieneAlojamientoQueCubreExcluyendo(
                        clienteId, c.getFechaInicio(), c.getFechaFin(), ESTADOS_ACTIVOS, reserva.getPublicId()))
                .toList();
    }

    private boolean esCarpaOSombrilla(RecursoEntity r) {
        Object real = Hibernate.unproxy(r);
        return real instanceof CarpaEntity || real instanceof SombrillaEntity;
    }

    /** Convierte la reserva a DTO y le suma los nombres de los recursos y los datos del cliente. */
    private ReservaDTO aDTO(ReservaEntity reserva) {
        return aDTO(reserva, solicitudesDeCancelacion(List.of(reserva)));
    }

    /** La última solicitud de cancelación de cada reserva, en una sola consulta para todo el listado. */
    private Map<Long, SolicitudClienteEntity> solicitudesDeCancelacion(List<ReservaEntity> reservas) {
        Map<Long, SolicitudClienteEntity> ultimas = new HashMap<>();
        if (reservas.isEmpty()) return ultimas;
        solicitudRepository.findByReserva_IdInOrderByIdAsc(reservas.stream().map(ReservaEntity::getId).toList())
                .forEach(s -> ultimas.put(s.getReserva().getId(), s));
        return ultimas;
    }

    private ReservaDTO aDTO(ReservaEntity reserva, Map<Long, SolicitudClienteEntity> solicitudes) {
        ReservaDTO dto = reservaMapper.convertToDTO(reserva);
        dto.setRecursosDetalle(reserva.getRecursos().stream()
                .map(r -> new RecursoResumenDTO(r.getPublicId(), r.getNombre(), tipoDe(r)))
                .toList());
        ClienteEntity cliente = reserva.getCliente();
        dto.setClienteNombre(cliente.getNombre() + " " + cliente.getApellido());
        dto.setClienteDni(cliente.getDni());
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        dto.setPagoOnline(pago != null && pago.getPreferenceIdMp() != null);
        dto.setRequiereRevision(reserva.isRequiereRevision());
        if (pago != null && pago.getEestadoPago() == EestadoPago.PAGADO) {
            dto.setCobro(new CobroResumenDTO(pago.getMonto(), pago.getDescuento(),
                    pago.getMetodoPago(), pago.getFechaHoraCobro(), pago.getCobradoPor()));
        }
        SolicitudClienteEntity solicitud = solicitudes.get(reserva.getId());
        if (solicitud != null) {
            dto.setSolicitudCancelacion(new SolicitudCancelacionDTO(
                    solicitud.getEstado(), solicitud.getFechaSolicitud(), solicitud.getMotivoRechazo()));
        }
        return dto;
    }

    private ETipoRecurso tipoDe(RecursoEntity recurso) {
        Object real = Hibernate.unproxy(recurso);
        if (real instanceof CarpaEntity) return ETipoRecurso.CARPA;
        if (real instanceof SombrillaEntity) return ETipoRecurso.SOMBRILLA;
        if (real instanceof CocheraEntity) return ETipoRecurso.COCHERA;
        return null; // mesa, pileta: no se reservan desde el catálogo
    }

    /**
     * Rechaza la cancelación si deja cocheras sueltas, salvo que se confirme cancelarlas también. Se bloquean y se
     * validan todas antes de cancelar alguna: si una está paga, no se invalida el link de Mercado Pago de otra.
     */
    private void resolverCocherasDependientes(ReservaEntity reserva, boolean cancelarTambien) {
        List<ReservaEntity> dependientes = cocherasQueQuedanSinAlojamiento(reserva);
        if (dependientes.isEmpty()) return;

        if (!cancelarTambien) {
            throw new ReservaException("Hay una cochera reservada dentro de estas fechas que quedaría sin carpa ni sombrilla. "
                    + "Para continuar hay que confirmar que también se cancele la cochera", reserva.getPublicId().toString());
        }
        List<ReservaEntity> aCancelar = new ArrayList<>();
        for (ReservaEntity cochera : enOrdenDeBloqueo(dependientes)) {
            PagoReservaEntity pagoCochera = bloquearYReleer(cochera);
            // Otra operación la cerró mientras tanto: no hay nada que cancelar
            if (!ESTADOS_ACTIVOS.contains(cochera.getEstadoReserva())) continue;
            if (pagoCochera != null && pagoCochera.getEestadoPago() == EestadoPago.PAGADO) {
                throw new DatosInvalidoException("La cochera asociada ya está paga. Contactá al administrador para cancelarla", "ReservaEntity");
            }
            aCancelar.add(cochera);
        }
        String detalle = "Cancelada junto con la reserva " + reserva.getPublicId().toString().substring(0, 8);
        aCancelar.forEach(cochera -> marcarCancelada(cochera, detalle));
    }

    /** Siempre el mismo orden (por id, después de su carpa o sombrilla): evita bloqueos cruzados. */
    private List<ReservaEntity> enOrdenDeBloqueo(List<ReservaEntity> cocheras) {
        return cocheras.stream()
                .sorted(Comparator.comparing(ReservaEntity::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * Bloquea la reserva (casi siempre, una cochera), la relee y devuelve su pago actual (null si no tiene). El cobro en el mostrador bloquea la
     * misma fila, así que uno espera al otro.
     *
     * El bloqueo cubre la fila de la reserva, no la del pago: si la cochera no tenía pago, el cobro que se acaba de
     * registrar se busca con otra consulta. Para que esa consulta lo vea, la transacción tiene que ser
     * READ_COMMITTED; con el aislamiento por defecto de MySQL seguiría viendo la foto del comienzo.
     */
    private PagoReservaEntity bloquearYReleer(ReservaEntity reserva) {
        entityManager.refresh(reserva, LockModeType.PESSIMISTIC_WRITE);
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (pago != null) {
            entityManager.refresh(pago, LockModeType.PESSIMISTIC_WRITE);
            return pago;
        }
        return ipagoRepository.findByReservaPublicId(reserva.getPublicId())
                .map(PagoReservaEntity.class::cast)
                .orElse(null);
    }

    private void marcarCancelada(ReservaEntity reserva, String detalle) {
        invalidarLinkPendiente(reserva);
        reserva.setEstadoReserva(EReservaEstado.CANCELADA);
        reserva.setReservado(false);
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        // Un cobro ya anulado conserva ese estado (es la huella de que hubo dinero y se devolvió)
        if (pago != null && pago.getEestadoPago() != EestadoPago.ANULADO) {
            pago.setEestadoPago(EestadoPago.RECHAZADO);
            ipagoRepository.save(pago);
        }
        reservaRepository.save(reserva);
        auditoria.registrar(reserva, EAccionReserva.CANCELADA, null, detalle);
    }





    private double obtenerPrecioVigente(RecursoEntity recurso, LocalDate fechaInicio, LocalDate fechaFin, EModalidad modalidad){
        if (recurso.getPrecioRecurso() == null || recurso.getPrecioRecurso().isEmpty()) {
            throw new EntidadNoEncontradaException("El recurso no tiene ninguna tarifa configurada"+ recurso.getPublicId().toString(), "RecursoEntity");
        }

        return recurso.getPrecioRecurso().stream()
                .filter(precio -> precio.getModalidad() == modalidad
                        && !fechaInicio.isBefore(precio.getFechaVigencia())
                        && !fechaFin.isAfter(precio.getFechaCaducada()))
                .map(PrecioRecursoEntity::getPrecio)
                .findFirst()
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "No existe una tarifa vigente para todo el período de " + fechaInicio + " a " + fechaFin + ". Este recurso no estará disponible en esas fechas",
                        recurso.getPublicId().toString()));
    }

    private LocalDate calcularFechaFin(EModalidad modalidad, LocalDate inicio, LocalDate finSolicitada) {
        return switch (modalidad) {
            case DIA -> finSolicitada;
            case QUINCENA -> inicio.plusDays(14);
            case MES -> inicio.plusMonths(1).minusDays(1);
            case TEMPORADA -> temporadaValidator.obtenerConfiguracionVigente().getFin_temporada();
        };
    }

    private void validarReglaCochera(ClienteEntity cliente, List<RecursoEntity> recursos,
                                     LocalDate inicio, LocalDate fin) {
        boolean hayCochera = recursos.stream().anyMatch(r -> r instanceof CocheraEntity);
        if (!hayCochera) return;

        boolean hayAlojamiento = recursos.stream()
                .anyMatch(r -> r instanceof CarpaEntity || r instanceof SombrillaEntity);
        if (hayAlojamiento) return; // viaja junto a su carpa/sombrilla: mismas fechas

        boolean cubierta = reservaRepository.clienteTieneAlojamientoQueCubre(
                cliente.getPublicId(), inicio, fin,
                List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA));
        if (!cubierta) {
            throw new ReservaException(
                    "La cochera necesita una carpa o sombrilla reservada cuyas fechas incluyan las de la cochera", "ReservaEntity");
        }
    }

    @Transactional
    @Override
    public ReservaDTO reservarSinPago(ReservaDTO dto) {
        validarAnticipacionPagoEnBalneario(dto.getFechaInicio());
        ReservaEntity reserva = this.crearReservaInicial(dto);

        DatosReservaEmail datosEmail = DatosReservaEmail.de(reserva);
        notificador.despuesDelCommit("solicitud de reserva recibida",
                () -> emailService.solicitudReservaRecibida(datosEmail));

        return aDTO(reserva);
    }

    @Transactional
    @Override
    public ReservaDTO confirmarReserva(UUID reservaPublicId) {
        ReservaEntity reserva = buscarPendiente(reservaPublicId);
        reserva.setEstadoReserva(EReservaEstado.CONFIRMADA);
        reserva.setReservado(true);
        ReservaEntity guardada = reservaRepository.save(reserva);
        auditoria.registrar(guardada, EAccionReserva.CONFIRMADA, null, null);
        DatosReservaEmail datosEmail = DatosReservaEmail.de(guardada);
        notificador.despuesDelCommit("reserva confirmada por el personal",
                () -> emailService.reservaConfirmada(datosEmail));
        return aDTO(guardada);
    }

    @Transactional
    @Override
    public ReservaDTO rechazarReserva(UUID reservaPublicId) {
        ReservaEntity reserva = buscarPendiente(reservaPublicId);
        invalidarLinkPendiente(reserva);
        reserva.setEstadoReserva(EReservaEstado.RECHAZADA);
        reserva.setReservado(false);
        ReservaEntity guardada = reservaRepository.save(reserva);
        auditoria.registrar(guardada, EAccionReserva.RECHAZADA, null, null);
        DatosReservaEmail datosEmail = DatosReservaEmail.de(guardada);
        notificador.despuesDelCommit("solicitud rechazada",
                () -> emailService.solicitudRechazada(datosEmail));
        return aDTO(guardada);
    }


    /**
     * Una reserva que se paga en el balneario bloquea el recurso sin pago hasta que termina su día de inicio.
     * Para que ese bloqueo sea corto, solo se acepta si empieza dentro de DIAS_ANTICIPACION_PAGO_EN_BALNEARIO
     * días; más adelante se paga online.
     */
    @Override
    public void validarAnticipacionPagoEnBalneario(LocalDate fechaInicio) {
        if (fechaInicio != null && fechaInicio.isAfter(LocalDate.now().plusDays(DIAS_ANTICIPACION_PAGO_EN_BALNEARIO))) {
            throw new ReservaException("Pagar en el balneario solo se puede en reservas que empiezan dentro de los próximos "
                    + DIAS_ANTICIPACION_PAGO_EN_BALNEARIO + " días. Para fechas posteriores, pagá online con Mercado Pago",
                    "ReservaEntity");
        }
    }

    /**
     * Una reserva que se cancela o rechaza no debe poder pagarse online después: si tiene un link de
     * Mercado Pago sin pagar, se hace vencer. Una falla se registra y no corta la cancelación (ADR 0005);
     * si igual llega un pago, el webhook no revive la reserva y lo marca para devolver.
     */
    private void invalidarLinkPendiente(ReservaEntity reserva) {
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (pago == null || pago.getPreferenceIdMp() == null || pago.getEestadoPago() == EestadoPago.PAGADO) return;
        try {
            mercadoPagoService.invalidarPreferenciaPago(pago.getPreferenceIdMp(), reserva.getFechaCreacion());
        } catch (Exception e) {
            log.error("No se pudo invalidar el link de Mercado Pago de la reserva {}", reserva.getPublicId(), e);
        }
    }

    /**
     * Al vencer una carpa o sombrilla, sus cocheras dependientes quedan sin alojamiento: se cancelan si no están
     * cobradas (con mail). Una cochera cobrada no se toca: queda marcada para que el personal la revise.
     *
     * Cada cochera se bloquea y se relee antes de decidir: el cobro en el mostrador bloquea la misma fila, así que
     * uno espera al otro y no se cancela una cochera recién cobrada. Se bloquean siempre en orden de id
     * (carpa → cocheras; el cobro bloquea una sola reserva): no hay bloqueos cruzados.
     */
    private void cancelarCocherasPorVencimiento(ReservaEntity reserva) {
        String codigo = reserva.getPublicId().toString().substring(0, 8);
        for (ReservaEntity cochera : enOrdenDeBloqueo(cocherasQueQuedanSinAlojamiento(reserva))) {
            PagoReservaEntity pagoCochera = bloquearYReleer(cochera);
            if (!ESTADOS_ACTIVOS.contains(cochera.getEstadoReserva())) {
                // Otra operación la cerró mientras tanto (cancelada, rechazada, vencida): no hay nada que hacer
                continue;
            }
            if (pagoCochera != null && pagoCochera.getEestadoPago() == EestadoPago.PAGADO) {
                log.warn("La cochera {} quedó sin carpa ni sombrilla al vencer la reserva {} y está cobrada: revisarla",
                        cochera.getPublicId(), reserva.getPublicId());
                auditoria.marcarParaRevisar(cochera,
                        "Venció la reserva " + codigo + " (su carpa o sombrilla) y la cochera está cobrada: revisarla");
                continue;
            }
            marcarCancelada(cochera, "Cancelada porque venció la reserva " + codigo + " (su carpa o sombrilla)");
            DatosReservaEmail datosCochera = DatosReservaEmail.de(cochera);
            notificador.despuesDelCommit("cochera cancelada por vencimiento",
                    () -> emailService.cancelacionReserva(datosCochera));
        }
    }

    @Transactional
    @Override
    public ReservaDTO resolverRevision(UUID reservaPublicId, String motivo) {
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(reservaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString()));
        if (!reserva.isRequiereRevision()) {
            throw new DatosInvalidoException("Esta reserva no tiene avisos para revisar", "ReservaEntity");
        }
        reserva.setRequiereRevision(false);
        reservaRepository.save(reserva);
        auditoria.registrar(reserva, EAccionReserva.REVISION_RESUELTA, motivo.trim(), null);
        return aDTO(reserva);
    }

    /**
     * Reserva pendiente leída con bloqueo: el webhook de Mercado Pago, el cobro en el mostrador y el vencimiento
     * bloquean la misma fila, así que confirmar o rechazar espera a que terminen y ve el estado que dejaron
     * (no se rechaza una reserva que se acaba de pagar).
     */
    private ReservaEntity buscarPendiente(UUID publicId) {
        ReservaEntity reserva = reservaRepository.bloquearPorPublicId(publicId)
                .orElseThrow(() -> new ReservaException("La reserva especificada no existe.", publicId.toString()));
        if (reserva.getEstadoReserva() != EReservaEstado.PENDIENTE) {
            throw new ReservaException("Solo se pueden resolver reservas pendientes. Estado actual: "
                    + reserva.getEstadoReserva(), publicId.toString());
        }
        return reserva;
    }

}