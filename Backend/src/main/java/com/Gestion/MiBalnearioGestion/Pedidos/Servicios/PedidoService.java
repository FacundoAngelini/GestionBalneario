package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.*;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.DetallePedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.PedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IPedidoService;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.MesaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.CarpaRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.MesaRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.SombrillaRepositorio;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPedidoEmail;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.Gestion.MiBalnearioGestion.Usuarios.Exception.CuentaNoEncontradaException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
@Service
@RequiredArgsConstructor
@Slf4j
public class PedidoService implements IPedidoService {

    private final IPedidoRepository pedidoRepository;
    private final MesaRepositorio mesaRepository;
    private final CarpaRepositorio carpaRepository;
    private final SombrillaRepositorio sombrillaRepository;
    private final ClientesRepository clienteRepository;
    private final IDetallePedidoService detallePedidoService;
    private final PedidoMapper pedidoMapper;
    private final MercadoPagoService mercadoPagoService;
    private final IPagoRepository pagoRepository;
    private final EmailService emailService;
    private final Notificador notificador;
    private final EmpleadosRepositorio empleadosRepositorio;
    private final ITicketRepository ticketRepository;
    private final DetallePedidoMapper detallePedidoMapper;
    private final AlcancePedidos alcancePedidos; // 6C.1
    private final IPagoPedidoGastronomicoService pagoPedidoGastronomicoService;
    private final IPagoADevolverRepository pagoADevolverRepository; // C.6
    private final ActorActual actorActual;
    private final ReservaRepository reservaRepository; // F.6-B: el pedido online exige la reserva del lugar
    private final EntityManager entityManager;

    // Medios con los que se cobra una mesa: efectivo o el posnet de Mercado Pago
    private static final Set<MetodoPago> MEDIOS_COBRO_MESA = Set.of(MetodoPago.EFECTIVO, MetodoPago.MERCADO_PAGO);
    // Pedido para llevar que paga ahora: los mismos medios que una mesa
    private static final Set<MetodoPago> MEDIOS_COBRO_PRESENCIAL = MEDIOS_COBRO_MESA;

    @Transactional(readOnly = true)
    @Override
    public PedidoResponse buscarPorPublicId(UUID publicId) {
        PedidoEntity pedido = pedidoRepository.findByPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado" + publicId.toString(), "PedidoEntity"));
        alcancePedidos.verificar(pedido);
        return pedidoMapper.convertToResponseDTO(pedido);
    }

    /**
     * Pedidos del cliente logueado (sale del token), del más nuevo al más viejo. El link de pago va solo
     * en un pedido online sin pagar que todavía no venció; en el resto queda null.
     */
    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> listarDelCliente() {
        String usuario = actorActual.obtener().usuario();
        ClienteEntity cliente = clienteRepository.findByUsuario_Credencial_NombreUsuario(usuario).orElse(null);
        if (cliente == null) {
            log.warn("El usuario {} pidió sus pedidos pero no tiene un cliente asociado.", usuario);
            return List.of();
        }
        LocalDateTime ahora = LocalDateTime.now();
        return pedidoRepository.findByCliente_PublicIdOrderByFechaCreacionDesc(cliente.getPublicId()).stream()
                .map(pedido -> {
                    PedidoResponse response = pedidoMapper.convertToResponseDTO(pedido);
                    if (response.getVencimientoPago() != null && response.getVencimientoPago().isAfter(ahora)) {
                        response.setLinkPago(linkPagoVigente(pedido.getPublicId()));
                    }
                    return response;
                })
                .toList();
    }

    private String linkPagoVigente(UUID pedidoPublicId) {
        return pagoRepository.findPagoPorPedidoLugar(pedidoPublicId)
                .filter(pago -> pago instanceof PagoPedidoLugarEntity pl && pl.getEestadoPago() == EestadoPago.PENDIENTE)
                .map(pago -> ((PagoPedidoLugarEntity) pago).getLinkPagoMp())
                .orElse(null);
    }

    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> buscarTodos(ETipoPedido tipoPedido, EEstadoPedido estadoPedido, LocalDate fecha) {
        Optional<Set<ETipoPedido>> permitidos = alcancePedidos.tiposPermitidos();
        if (tipoPedido != null && permitidos.isPresent() && !permitidos.get().contains(tipoPedido)) {
            throw new AccessDeniedException("No tiene permisos sobre pedidos de tipo " + tipoPedido);
        }

        PredicateSpecification<PedidoEntity> spec =
                PredicateSpecification.allOf(
                        PedidoSpecification.tipoIgual(tipoPedido),
                        PedidoSpecification.tipoEn(permitidos.orElse(null)),
                        PedidoSpecification.estadoIgual(estadoPedido),
                        PedidoSpecification.fechaIgual(fecha)
                );

        List<PedidoResponse> pedidos = pedidoRepository.findAll(spec).stream()
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
        return conCobro(pedidos);
    }

    /** Agrega a los pedidos pagados cómo se cobraron, con una sola consulta para toda la lista. */
    private List<PedidoResponse> conCobro(List<PedidoResponse> pedidos) {
        List<UUID> pagados = pedidos.stream()
                .filter(p -> p.getEstadoPedido() == EEstadoPedido.CONFIRMADO)
                .map(PedidoResponse::getPublicId)
                .toList();
        if (pagados.isEmpty()) return pedidos;
        Map<UUID, CobroPedidoDTO> cobros = new HashMap<>();
        pagoRepository.cobrosDePedidos(pagados).forEach(c -> cobros.put(c.pedidoPublicId(), c));
        pedidos.forEach(p -> p.setCobro(cobros.get(p.getPublicId())));
        return pedidos;
    }



    @Transactional
    @Override
    public PedidoResponse crearPedidoMesa(PedidoLugarDTO dto) {
        MesaEntity mesa = mesaRepository.bloquearPorPublicId(dto.getRecursoPublicId())
                .orElseThrow(() -> new EntidadNoEncontradaException("Mesa no encontrada", dto.getRecursoPublicId().toString()));

        ClienteEntity cliente = dto.getClienteId() == null
                ? null
                : clienteRepository.findByPublicId(dto.getClienteId()).orElse(null);
        return crearCuentaMesa(mesa, dto.getPedidos(), cliente);
    }

    @Transactional
    @Override
    public PedidoResponse abrirCuentaMesa(UUID mesaPublicId) {
        MesaEntity mesa = mesaRepository.bloquearPorPublicId(mesaPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Mesa no encontrada", mesaPublicId.toString()));

        return crearCuentaMesa(mesa, List.of(), null);
    }

    private PedidoResponse crearCuentaMesa(
            MesaEntity mesa,
            List<DetallePedidoRequest> detalles,
            ClienteEntity cliente) {
        if (!pedidoRepository.findPedidosDeMesa(mesa.getNumero(), ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO).isEmpty()) {
            throw new ConflictoEstadoException("La mesa " + mesa.getNumero() + " ya tiene una cuenta abierta.");
        }

        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .pedido(mesa)
                .cliente(cliente)
                .fechaPedido(LocalDate.now())
                .fechaCreacion(LocalDateTime.now())
                .tipoPedido(ETipoPedido.MESA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();

        // Queda registrado quién abrió la mesa ; el admin no es empleado y no se registra
        EmpleadoEntity quienAbre = empleadoLogueado();
        if (quienAbre != null) {
            pedido.getEmpleados().add(quienAbre);
        }

        pedido = pedidoRepository.save(pedido);
        agregarDetalles(pedido, detalles);

        return pedidoMapper.convertToResponseDTO(pedidoRepository.save(pedido));
    }



    @Transactional
    @Override
    public DetallePedidoResponse agregarDetalleAMesa(UUID pedidoPublicId, DetallePedidoRequest request) {
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));

        if (pedido.getTipoPedido() != ETipoPedido.MESA) {
            throw new DatosInvalidoException("Para pedidos online no se pueden agregar ítems individuales. Debe cancelar y recrear el pedido.", "PedidoEntity");
        }

        alcancePedidos.verificar(pedido);
        if (pedido.getEstadoPedido() == EEstadoPedido.CONFIRMADO) {
            throw new ConflictoEstadoException("El pedido ya fue pagado. No se pueden añadir más productos.");
        }
        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new ConflictoEstadoException("El pedido está cancelado. No se pueden añadir productos.");
        }
        if (pedido instanceof PedidoLugarEntity lugar && lugar.isCuentaCerrada()) {
            throw new ConflictoEstadoException("La cuenta de la mesa está cerrada. No se pueden añadir productos.");
        }

        // Solo el producto nuevo pasa por cocina: los demás conservan su estado
        pedido.fijarEstadoDeLineasViejas();
        DetallePedidoEntity detalle = detallePedidoService.crearDetallePedido(request, pedido);
        pedido.getDetallePedidos().add(detalle);
        pedido.recalcularEstadoCocina();
        pedidoRepository.save(pedido);

        return detallePedidoMapper.convertToResponseDTO(detalle);
    }


    @Transactional
    @Override
    public void cancelarPedido(UUID publicId) {
        // Bloqueado para no cancelar un pedido que se está cobrando al mismo tiempo
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", publicId.toString()));
        // Si cancela el cliente, el control de permisos (esDuenioDelPedido) ya lo había cargado en este mismo
        // request y el bloqueo devuelve esa copia: se relee para ver un pago que haya entrado mientras tanto
        entityManager.refresh(pedido, LockModeType.PESSIMISTIC_WRITE);
        alcancePedidos.verificar(pedido);

        if (pedido.getEstadoPedido() == EEstadoPedido.CONFIRMADO) {
            throw new DatosInvalidoException("No puedes cancelar un pedido que ya fue pagado. Por favor, acércate a la caja", "PedidoEntity");
        }
        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new DatosInvalidoException("El pedido ya se encuentra cancelado", "PedidoEntity");
        }
        // El repartidor no cancela pedidos. El endpoint ya lo rechaza; esto cubre a quien además es mozo
        if (pedido.getTipoPedido() != ETipoPedido.MESA && tieneRol("ROLE_REPARTIDOR")
                && alcancePedidos.tiposPermitidos().isPresent()) {
            throw new AccessDeniedException("Un pedido de carpa o sombrilla lo cancela el cajero, el gerente o el admin");
        }

        pedido.setEstadoPedido(EEstadoPedido.CANCELADO);
        pedidoRepository.save(pedido);

        // invalidamos el link de mp
        pagoRepository.findPagoPorPedidoLugar(pedido.getPublicId()).ifPresent(pago -> {
            if (pago instanceof PagoPedidoLugarEntity pagoLugar && pagoLugar.getPreferenceIdMp() != null) {
                mercadoPagoService.invalidarPreferenciaPago(pagoLugar.getPreferenceIdMp(), pedido.getFechaCreacion());
                pagoLugar.setEestadoPago(EestadoPago.RECHAZADO);
                pagoRepository.save(pagoLugar);
            }
        });

        // el aviso ya no depende de que exista un pago
        if (pedido instanceof PedidoLugarEntity lugar && lugar.getCliente() != null) {
            DatosPedidoEmail datosEmail = DatosPedidoEmail.de(lugar);
            notificador.despuesDelCommit("pedido cancelado",
                    () -> emailService.pedidoCancelado(datosEmail));
        } else {
            log.info("Pedido {} cancelado sin aviso por mail (sin cliente asociado)", pedido.getPublicId());
        }
    }


    /**
     * Cancela un pedido ya cobrado (online o en el mostrador). No hay reembolso por la API de Mercado Pago (C.6):
     * el pago pasa a ANULADO y queda en pagos_a_devolver (CANCELACION_PEDIDO_PAGADO) con el monto, el método y
     * quién canceló, para devolverlo a mano (panel de Mercado Pago o caja). Se permite aunque ya esté ENTREGADO
     * (por ejemplo, un reclamo). El pedido se lee bloqueado, igual que al cobrar o cancelar.
     */
    @Transactional
    @Override
    public void cancelarPedidoPagadoConReembolso(UUID pedidoPublicId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new DatosInvalidoException("El motivo es obligatorio", "PedidoEntity");
        }
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));

        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new DatosInvalidoException("Este pedido ya fue cancelado previamente.", "PedidoEntity");
        }

        if (pedido.getEstadoPedido() != EEstadoPedido.CONFIRMADO) {
            throw new AccionInvalidaException("Este método es solo para pedidos pagados de forma efectiva o confirmados.", "PedidoEntity");
        }

        pedido.setEstadoPedido(EEstadoPedido.CANCELADO);
        pedidoRepository.save(pedido);

        ActorActual.Actor actor = actorActual.obtener();
        String motivoLimpio = motivo.trim();
        pagoRepository.findPagoPorPedidoLugar(pedido.getPublicId()).ifPresentOrElse(pago -> {
            if (!(pago instanceof PagoPedidoLugarEntity pagoLugar)) return;
            EestadoPago estadoAnterior = pagoLugar.getEestadoPago();
            boolean cobrado = estadoAnterior == EestadoPago.PAGADO;
            pagoLugar.setEestadoPago(EestadoPago.ANULADO);
            pagoRepository.save(pagoLugar);
            if (cobrado) {
                registrarCobroADevolver(pagoLugar, actor.usuario(), motivoLimpio);
            } else {
                log.warn("Pedido {} cancelado como pagado, pero su pago estaba {}: no queda nada a devolver.",
                        pedido.getPublicId(), estadoAnterior);
            }
        }, () -> log.warn("Pedido {} cancelado como pagado sin pago registrado: no queda nada a devolver.",
                pedido.getPublicId()));

        log.info("Pedido pagado {} cancelado por {}. Motivo: {}", pedido.getPublicId(), actor.usuario(), motivoLimpio);

        if (pedido instanceof PedidoLugarEntity lugar && lugar.getCliente() != null) {
            DatosPedidoEmail datosEmail = DatosPedidoEmail.de(lugar);
            notificador.despuesDelCommit("pedido cancelado con pago anulado",
                    () -> emailService.pedidoCanceladoConPagoAnulado(datosEmail));
        } else {
            log.info("Pedido {} cancelado sin aviso por mail (sin cliente asociado)", pedido.getPublicId());
        }
    }

    /**
     * El cobro del pedido cancelado queda para devolver a mano. Online = tiene id de pago de Mercado Pago (lo pone
     * solo el webhook); el posnet también figura como MERCADO_PAGO pero sin id, y se devuelve por el mismo medio.
     */
    private void registrarCobroADevolver(PagoPedidoLugarEntity pago, String usuario, String motivo) {
        boolean online = pago.getPaymentIdMp() != null;
        String detalle = "Pedido cobrado cancelado por " + usuario + ". Motivo: " + motivo
                + ". Cobrado con " + pago.getMetodoPago() + (online ? " online" : " en el mostrador")
                + " ($" + pago.getMonto() + "): "
                + (online ? "devolverlo desde Mercado Pago" : "devolverlo por el mismo medio (caja o posnet)");
        pagoADevolverRepository.save(PagoADevolverEntity.builder()
                .paymentIdMp(pago.getPaymentIdMp())
                .pago(pago)
                .monto(BigDecimal.valueOf(pago.getMonto()))
                .moneda("ARS")
                .metodoPago(pago.getMetodoPago())
                .motivo(EMotivoDevolucion.CANCELACION_PEDIDO_PAGADO)
                .detalle(detalle.length() > 500 ? detalle.substring(0, 500) : detalle)
                .fechaRegistro(LocalDateTime.now())
                .build());
    }

    private RecursoEntity resolverRecurso(PedidoLugarDTO dto) {
        return switch (dto.getTipoPedido()) {
            case CARPA -> carpaRepository.findByPublicId(dto.getRecursoPublicId())
                    .orElseThrow(() -> new EntidadNoEncontradaException("Carpa no encontrada", dto.getRecursoPublicId().toString()));
            case SOMBRILLA -> sombrillaRepository.findByPublicId(dto.getRecursoPublicId())
                    .orElseThrow(() -> new EntidadNoEncontradaException("Sombrilla no encontrada", dto.getRecursoPublicId().toString()));
            default -> throw new DatosInvalidoException("Tipo inválido para pedido online: " + dto.getTipoPedido(), "PedidoEntity");
        };
    }

    private void agregarDetalles(PedidoEntity pedido, List<DetallePedidoRequest> detallesRequest) {
        if (detallesRequest == null || detallesRequest.isEmpty()) return;
        for (DetallePedidoRequest req : detallesRequest) {
            DetallePedidoEntity detalle = detallePedidoService.crearDetallePedido(req, pedido);
            pedido.getDetallePedidos().add(detalle);
        }
    }


    @Transactional
    @Override
    public PedidoResponse crearPedidoLugarOnline(PedidoLugarDTO dto) {
        if (dto.getClienteId() == null) {
            throw new DatosInvalidoException("Debe indicar el cliente", "PedidoEntity");
        }

        ClienteEntity cliente = clienteRepository.findByPublicId(dto.getClienteId())
                .orElseThrow(() -> new CuentaNoEncontradaException("Cliente no encontrado", dto.getClienteId().toString()));

        RecursoEntity recurso = resolverRecurso(dto);

        // Se pide solo a la carpa o sombrilla que el cliente tiene reservada (confirmada) para hoy
        if (!reservaRepository.clienteTieneRecursoReservadoEn(
                cliente.getPublicId(), recurso.getPublicId(), EReservaEstado.CONFIRMADA, LocalDate.now())) {
            throw new AccionInvalidaException(
                    "Para pedir a esta carpa o sombrilla necesitás una reserva confirmada que incluya el día de hoy", "PedidoEntity");
        }

        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .pedido(recurso)
                .cliente(cliente)
                .fechaPedido(LocalDate.now())
                .fechaCreacion(LocalDateTime.now())
                .tipoPedido(dto.getTipoPedido())
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .build();

        pedido = pedidoRepository.save(pedido);
        agregarDetalles(pedido, dto.getPedidos());

        double monto = calcularTotal(pedido);

        PagoPedidoLugarEntity pago = PagoPedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .monto(monto)
                .eestadoPago(EestadoPago.PENDIENTE)
                .fechaPago(LocalDate.now())
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .pedido(pedido)
                .build();
        pagoRepository.save(pago);

        MercadoPagoService.PreferenciaMP preferencia = mercadoPagoService
                .crearPreferenciaPago(pago.getPublicId(), monto,
                        "Balneario - Pedido #" + pedido.getPublicId().toString().substring(0, 8),
                        PedidoLugarEntity.MINUTOS_PARA_PAGAR_ONLINE, MercadoPagoService.OperacionPago.PEDIDO, pedido.getPublicId());

        pago.setPreferenceIdMp(preferencia.preferenceId());
        pago.setLinkPagoMp(preferencia.initPoint()); // F.6-B: para retomar el pago desde "mis pedidos"
        pagoRepository.save(pago);


        DatosPedidoEmail datosEmail = DatosPedidoEmail.de(pedido);
        String linkPago = preferencia.initPoint();
        notificador.despuesDelCommit("pedido pendiente de pago",
                () -> emailService.enviarLinkPagoPedido(datosEmail, linkPago));

        PedidoResponse response = pedidoMapper.convertToResponseDTO(pedido);
        response.setLinkPago(preferencia.initPoint());
        return response;
    }

    @Transactional
    @Override
    public PedidoPresencialResponse crearPedidoLugarPresencial(PedidoLugarDTO dto) {
        // Pedido para llevar del cajero: paga ahora o lo cobra el repartidor al entregar
        boolean pagaAlEntregar = Boolean.TRUE.equals(dto.getPagaAlEntregar());

        if (pagaAlEntregar && dto.getMetodoPago() != null) {
            throw new DatosInvalidoException(
                    "Un pedido que paga al entregar no lleva medio de pago: lo elige el repartidor al cobrar", "PedidoEntity");
        }
        // Set.of no admite contains(null): se chequea antes
        if (!pagaAlEntregar && (dto.getMetodoPago() == null || !MEDIOS_COBRO_PRESENCIAL.contains(dto.getMetodoPago()))) {
            throw new DatosInvalidoException(
                    "Si paga ahora, el medio de pago es EFECTIVO o MERCADO_PAGO (posnet)", "PedidoEntity");
        }
        if (dto.getPedidos() == null || dto.getPedidos().isEmpty()) {
            throw new DatosInvalidoException("El pedido no tiene productos", "PedidoEntity");
        }

        RecursoEntity recurso = resolverRecurso(dto);

        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .pedido(recurso)
                .fechaPedido(LocalDate.now())
                .fechaCreacion(LocalDateTime.now())
                .tipoPedido(dto.getTipoPedido())
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .estadoCocina(EEstadoCocina.PENDIENTE)
                .pagaAlEntregar(pagaAlEntregar)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();

        // El empleado que carga el pedido sale del token; el admin no es empleado y no se registra
        EmpleadoEntity quienCarga = empleadoLogueado();
        if (quienCarga != null) {
            pedido.getEmpleados().add(quienCarga);
        }

        pedido = pedidoRepository.save(pedido);
        agregarDetalles(pedido, dto.getPedidos());
        pedido = pedidoRepository.save(pedido);

        if (pagaAlEntregar) {
            // Entra a cocina sin pagar; no vence (el scheduler lo saltea) y se cancela a mano
            return new PedidoPresencialResponse(pedidoMapper.convertToResponseDTO(pedido), null);
        }

        // Paga ahora: mismo cobro que cobrar-efectivo / cobrar-mesa (descuento en efectivo, ticket).
        // Pasa a CONFIRMADO y entra a cocina.
        TicketEntity ticket = pagoPedidoGastronomicoService.registrarCobro(pedido, quienCarga, dto.getMetodoPago());
        return new PedidoPresencialResponse(pedidoMapper.convertToResponseDTO(pedido), armarTicket(ticket, pedido));
    }

    private double calcularTotal(PedidoEntity pedido) {
        return pedido.getDetallePedidos().stream()
                .mapToDouble(DetallePedidoEntity::getPrecio)
                .sum();
    }

    // Para pasar a un estado, el producto tiene que estar en el anterior
    private static final Map<EEstadoCocina, EEstadoCocina> PASO_PREVIO = Map.of(
            EEstadoCocina.PREPARANDO, EEstadoCocina.PENDIENTE,
            EEstadoCocina.LISTO, EEstadoCocina.PREPARANDO,
            EEstadoCocina.ENTREGADO, EEstadoCocina.LISTO);

    @Transactional
    @Override
    public PedidoResponse cambiarEstadoCocina(UUID publicId, EEstadoCocina nuevo) {
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", publicId.toString()));

        alcancePedidos.verificar(pedido);

        if (pedido.getEstadoPedido() == EEstadoPedido.CANCELADO) {
            throw new ConflictoEstadoException("El pedido está cancelado.");
        }
        // Sin pagar solo entran en cocina las mesas y los pedidos para llevar que paga el repartidor
        if (pedido.getEstadoPedido() == EEstadoPedido.PENDIENTE_PAGO && !entraACocinaSinPagar(pedido)) {
            throw new ConflictoEstadoException("El pedido todavía no fue pagado.");
        }
        // El repartidor cobra antes de entregar: nunca queda un pedido entregado sin cobrar
        if (nuevo == EEstadoCocina.ENTREGADO
                && pedido.getEstadoPedido() == EEstadoPedido.PENDIENTE_PAGO
                && esPagaAlEntregar(pedido)) {
            throw new ConflictoEstadoException("Primero hay que cobrar el pedido (cobrar-efectivo) y después marcarlo entregado.");
        }

        // Avanzan solo los productos que están en el paso anterior; el resto queda como está
        EEstadoCocina previo = PASO_PREVIO.get(nuevo);
        if (!pedido.tieneProductosEn(previo)) {
            EEstadoCocina actual = pedido.getEstadoCocina() == null ? EEstadoCocina.PENDIENTE : pedido.getEstadoCocina();
            throw new ConflictoEstadoException(
                    "El pedido está en '" + actual + "' y no puede pasar a '" + nuevo + "'.");
        }
        pedido.fijarEstadoDeLineasViejas();
        pedido.getDetallePedidos().stream()
                .filter(d -> d.getEstadoCocina() == previo)
                .forEach(d -> d.setEstadoCocina(nuevo));
        pedido.recalcularEstadoCocina();
        return pedidoMapper.convertToResponseDTO(pedidoRepository.save(pedido));
    }

    // El pedido vale lo que su producto más atrasado: en estos estados queda algo por preparar o llevar
    private static final List<EEstadoCocina> SIN_TERMINAR_DE_ENTREGAR =
            List.of(EEstadoCocina.PENDIENTE, EEstadoCocina.PREPARANDO, EEstadoCocina.LISTO);

    /** Mozo: sus mesas. Repartidor: carpas y sombrillas. Cajero, gerente y admin: todo. */
    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> listarEntregadosDeHoy() {
        Optional<Set<ETipoPedido>> permitidos = alcancePedidos.tiposPermitidos();
        return pedidoRepository.findByFechaPedidoAndEstadoPedidoNotOrderByFechaCreacionDesc(
                        LocalDate.now(), EEstadoPedido.CANCELADO).stream()
                .filter(p -> permitidos.isEmpty() || permitidos.get().contains(p.getTipoPedido()))
                .filter(p -> p.tieneProductosEn(EEstadoCocina.ENTREGADO))
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> listarCocina() {
        return pedidoRepository.findByEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
                        SIN_TERMINAR_DE_ENTREGAR,
                        EEstadoPedido.CANCELADO).stream()
                .filter(p -> p.getEstadoPedido() == EEstadoPedido.CONFIRMADO || entraACocinaSinPagar(p))
                .filter(p -> p.getTipoPedido() != ETipoPedido.MESA
                        || p.getEstadoPedido() == EEstadoPedido.CONFIRMADO
                        || (p.getDetallePedidos() != null && !p.getDetallePedidos().isEmpty()))
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> listarPedidosMesaListos() {
        // Una mesa puede tener algo listo aunque otro producto siga en preparación
        return pedidoRepository.findByTipoPedidoAndEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
                        ETipoPedido.MESA, SIN_TERMINAR_DE_ENTREGAR, EEstadoPedido.CANCELADO).stream()
                .filter(p -> p.tieneProductosEn(EEstadoCocina.LISTO))
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<EstadoMesaDTO> listarEstadoMesas() {
        Map<Long, PedidoLugarEntity> cuentaPorMesa = new HashMap<>();
        pedidoRepository.findByTipoPedidoAndEstadoPedidoOrderByFechaCreacionDesc(
                        ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO)
                .forEach(cuenta -> {
                    if (cuenta.getPedido() instanceof MesaEntity mesa) {
                        cuentaPorMesa.putIfAbsent(mesa.getId(), cuenta);
                    }
                });

        return mesaRepository.findAll(Sort.by("numero")).stream()
                .filter(mesa -> mesa.getNumero() >= 1 && mesa.getNumero() <= 50)
                .map(mesa -> {
                    PedidoLugarEntity cuenta = cuentaPorMesa.get(mesa.getId());
                    return new EstadoMesaDTO(
                            mesa.getPublicId(),
                            mesa.getNumero(),
                            cuenta == null ? null : cuenta.getPublicId(),
                            cuenta != null && cuenta.isCuentaCerrada());
                })
                .toList();
    }

    /** Mesas y pedidos para llevar que paga el repartidor: entran a cocina antes de cobrarse. */
    private boolean entraACocinaSinPagar(PedidoEntity pedido) {
        return pedido.getTipoPedido() == ETipoPedido.MESA || esPagaAlEntregar(pedido);
    }

    private boolean esPagaAlEntregar(PedidoEntity pedido) {
        return pedido instanceof PedidoLugarEntity lugar && lugar.isPagaAlEntregar();
    }

    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> listarReparto() {
        return pedidoRepository.findByEstadoCocinaAndEstadoPedidoNotOrderByFechaCreacionAsc(
                        EEstadoCocina.LISTO, EEstadoPedido.CANCELADO).stream()
                .filter(p -> p.getTipoPedido() != ETipoPedido.MESA)
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
    }


    @Transactional(readOnly = true)
    @Override
    public PedidoResponse buscarCuentaDeMesa(int numeroMesa) {
        mesaRepository.findByNumero(numeroMesa)
                .orElseThrow(() -> new EntidadNoEncontradaException("Mesa no encontrada", String.valueOf(numeroMesa)));

        // Si por datos viejos hubiera más de una abierta, se toma la más reciente
        PedidoLugarEntity pedido = pedidoRepository
                .findPedidosDeMesa(numeroMesa, ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO).stream()
                .findFirst()
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "La mesa " + numeroMesa + " no tiene una cuenta abierta", "PedidoEntity"));

        alcancePedidos.verificar(pedido);
        return pedidoMapper.convertToResponseDTO(pedido);
    }

    @Transactional
    @Override
    public PedidoResponse cerrarCuentaMesa(UUID pedidoPublicId) {
        PedidoLugarEntity pedido = bloquearPedidoDeMesa(pedidoPublicId);

        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            throw new ConflictoEstadoException("Solo se puede cerrar una cuenta abierta y sin pagar.");
        }
        if (pedido.isCuentaCerrada()) {
            throw new ConflictoEstadoException("La cuenta de la mesa ya está cerrada.");
        }
        if (pedido.getDetallePedidos() == null || pedido.getDetallePedidos().isEmpty()) {
            throw new DatosInvalidoException("No se puede cerrar una cuenta sin productos", "PedidoEntity");
        }

        pedido.setFechaCierreCuenta(LocalDateTime.now());
        return pedidoMapper.convertToResponseDTO(pedidoRepository.save(pedido));
    }

    /** Descarta una cuenta abierta sin productos (por ejemplo, una mesa tocada por error) y libera la mesa. */
    @Transactional
    @Override
    public void liberarMesa(UUID pedidoPublicId) {
        PedidoLugarEntity pedido = bloquearPedidoDeMesa(pedidoPublicId);

        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            throw new ConflictoEstadoException("Solo se puede liberar una cuenta abierta y sin pagar.");
        }
        if (pedido.getDetallePedidos() != null && !pedido.getDetallePedidos().isEmpty()) {
            throw new ConflictoEstadoException("La cuenta tiene productos: no se puede liberar la mesa.");
        }

        pedido.setEstadoPedido(EEstadoPedido.CANCELADO);
        pedidoRepository.save(pedido);
    }

    @Transactional
    @Override
    public PedidoResponse reabrirCuentaMesa(UUID pedidoPublicId) {
        PedidoLugarEntity pedido = bloquearPedidoDeMesa(pedidoPublicId);

        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            throw new ConflictoEstadoException("Solo se puede reabrir una cuenta sin pagar ni cancelar.");
        }
        if (!pedido.isCuentaCerrada()) {
            throw new ConflictoEstadoException("La cuenta de la mesa ya está abierta.");
        }

        pedido.setFechaCierreCuenta(null);
        return pedidoMapper.convertToResponseDTO(pedidoRepository.save(pedido));
    }

    @Transactional(readOnly = true)
    @Override
    public List<PedidoResponse> historialDeMesa(int numeroMesa, LocalDate fecha) {
        mesaRepository.findByNumero(numeroMesa)
                .orElseThrow(() -> new EntidadNoEncontradaException("Mesa no encontrada", String.valueOf(numeroMesa)));

        alcancePedidos.tiposPermitidos().ifPresent(tipos -> {
            if (!tipos.contains(ETipoPedido.MESA)) {
                throw new AccessDeniedException("No tiene permisos sobre pedidos de tipo " + ETipoPedido.MESA);
            }
        });

        return pedidoRepository.findHistorialDeMesa(numeroMesa, ETipoPedido.MESA, fecha).stream()
                .map(pedidoMapper::convertToResponseDTO)
                .toList();
    }

    @Transactional
    @Override
    public TicketPedidoDTO cobrarMesa(UUID pedidoPublicId, MetodoPago metodoPago) {
        // Primero se bloquea el pedido: un segundo cobro simultáneo espera y lo ve ya cobrado
        pedidoRepository.bloquearPorPublicId(pedidoPublicId);
        PedidoLugarEntity pedido = buscarPedidoDeMesa(pedidoPublicId);

        if (!MEDIOS_COBRO_MESA.contains(metodoPago)) {
            throw new DatosInvalidoException("Una mesa se cobra en EFECTIVO o con MERCADO_PAGO (posnet)", "PedidoEntity");
        }

        // Valida estado (pendiente de pago), que la cuenta esté cerrada y aplica el descuento si es efectivo
        TicketEntity ticket = pagoPedidoGastronomicoService.registrarCobro(pedido, empleadoLogueado(), metodoPago);
        return armarTicket(ticket, pedido);
    }

    @Transactional
    @Override
    public TicketPedidoDTO cobrarEfectivo(UUID pedidoPublicId) {
        return cobrar(pedidoPublicId, MetodoPago.EFECTIVO);
    }

    @Transactional
    @Override
    public TicketPedidoDTO cobrarPosnet(UUID pedidoPublicId) {
        return cobrar(pedidoPublicId, MetodoPago.MERCADO_PAGO);
    }

    private TicketPedidoDTO cobrar(UUID pedidoPublicId, MetodoPago metodoPago) {
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));

        // Mozo: solo mesas. Repartidor: solo carpas y sombrillas
        alcancePedidos.verificar(pedido);

        TicketEntity ticket = pagoPedidoGastronomicoService.registrarCobro(pedido, empleadoLogueado(), metodoPago);
        return armarTicket(ticket, pedido);
    }

    @Transactional
    @Override
    public CotizacionEfectivoDTO cotizarEfectivo(UUID pedidoPublicId) {
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));
        alcancePedidos.verificar(pedido);
        return pagoPedidoGastronomicoService.cotizarEfectivo(pedido);
    }

    @Transactional(readOnly = true)
    @Override
    public TicketPedidoDTO ticketDePedido(UUID pedidoPublicId) {
        PedidoEntity pedido = pedidoRepository.findByPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));
        alcancePedidos.verificar(pedido);

        TicketEntity ticket = pagoRepository.findPagoPorPedidoLugar(pedidoPublicId)
                .flatMap(pago -> ticketRepository.findByPagoEntityId(pago.getId()))
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "El pedido todavía no tiene ticket", pedidoPublicId.toString()));

        return armarTicket(ticket, pedido);
    }

    private PedidoLugarEntity buscarPedidoDeMesa(UUID pedidoPublicId) {
        PedidoEntity pedido = pedidoRepository.findByPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));
        alcancePedidos.verificar(pedido);

        if (pedido.getTipoPedido() != ETipoPedido.MESA || !(pedido instanceof PedidoLugarEntity lugar)) {
            throw new DatosInvalidoException("El pedido no es de una mesa", "PedidoEntity");
        }
        return lugar;
    }

    private PedidoLugarEntity bloquearPedidoDeMesa(UUID pedidoPublicId) {
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pedido no encontrado", pedidoPublicId.toString()));
        alcancePedidos.verificar(pedido);

        if (pedido.getTipoPedido() != ETipoPedido.MESA || !(pedido instanceof PedidoLugarEntity lugar)) {
            throw new DatosInvalidoException("El pedido no es de una mesa", "PedidoEntity");
        }
        return lugar;
    }

    /** true si el usuario logueado tiene ese rol (con prefijo ROLE_); false sin usuario (scheduler). */
    private boolean tieneRol(String rol) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> rol.equals(a.getAuthority()));
    }

    /** Empleado del token; null si el usuario no es empleado (por ejemplo, el admin). */
    private EmpleadoEntity empleadoLogueado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;
        return empleadosRepositorio.findByUsuario_Credencial_NombreUsuario(auth.getName()).orElse(null);
    }

    private TicketPedidoDTO armarTicket(TicketEntity ticket, PedidoEntity pedido) {
        PedidoResponse datos = pedidoMapper.convertToResponseDTO(pedido);
        EmpleadoEntity empleado = ticket.getEmpleado();

        double subtotal = calcularTotal(pedido);
        double descuentoPorcentaje = ticket.getPagoEntity() == null ? 0.0 : ticket.getPagoEntity().getDescuento();
        double descuentoMonto = Math.max(0.0, Math.round((subtotal - ticket.getTotal()) * 100.0) / 100.0);

        List<TicketPedidoDTO.Linea> lineas = pedido.getDetallePedidos().stream()
                .map(d -> TicketPedidoDTO.Linea.builder()
                        .producto(d.getProducto() == null ? null : d.getProducto().getNombre())
                        .cantidad(d.getCantidad())
                        .precioUnitario(d.precioUnitario())
                        .subtotal(d.getPrecio())
                        .build())
                .toList();

        return TicketPedidoDTO.builder()
                .ticketPublicId(ticket.getPublicId())
                .fechaTicket(ticket.getFechaTicket())
                .pedidoPublicId(pedido.getPublicId())
                .ubicacion(datos.getUbicacion())
                .lineas(lineas)
                .subtotal(subtotal)
                .descuentoPorcentaje(descuentoPorcentaje)
                .descuentoMonto(descuentoMonto)
                .total(ticket.getTotal())
                .metodoPago(ticket.getPagoEntity() == null ? null : ticket.getPagoEntity().getMetodoPago())
                .empleado(empleado == null ? null : empleado.getNombre() + " " + empleado.getApellido())
                .build();
    }
}