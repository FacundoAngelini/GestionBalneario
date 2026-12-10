package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosDevolucionEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.DevolucionClienteDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoADevolverMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Pagos a devolver (C.6). No hay reembolso por la API de Mercado Pago: la devolución se hace a mano (panel de
 * Mercado Pago o caja) y acá se registra con fecha, monto, motivo y quién la hizo. Solo ADMIN y GERENTE
 * (lo controla el @PreAuthorize del controlador). Desde C.6c el cliente ve los suyos (listarDelCliente) y recibe
 * un mail cuando se registra la devolución.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PagoADevolverService {

    private final IPagoADevolverRepository repository;
    private final PagoADevolverMapper mapper;
    private final ActorActual actorActual;
    private final ClientesRepository clientesRepository;
    private final Notificador notificador;
    private final EmailService emailService;

    /** PENDIENTE: del más viejo al más nuevo. DEVUELTO: la devolución más reciente primero. */
    @Transactional(readOnly = true)
    public List<PagoADevolverDTO> listar(EEstadoDevolucion estado) {
        List<PagoADevolverEntity> filas = estado == EEstadoDevolucion.DEVUELTO
                ? repository.findByEstadoOrderByFechaRegistroDevolucionDesc(EEstadoDevolucion.DEVUELTO)
                : repository.findByEstadoOrderByFechaRegistroAsc(EEstadoDevolucion.PENDIENTE);
        return filas.stream().map(mapper::convertToDTO).toList();
    }

    /**
     * Pagos a devolver del cliente logueado (C.6c), de sus reservas y sus pedidos, el más nuevo primero.
     * El cliente sale del token, nunca de un parámetro: cada uno ve solo lo suyo.
     */
    @Transactional(readOnly = true)
    public List<DevolucionClienteDTO> listarDelCliente() {
        String usuario = actorActual.obtener().usuario();
        ClienteEntity cliente = clientesRepository.findByUsuario_Credencial_NombreUsuario(usuario).orElse(null);
        if (cliente == null) {
            log.warn("El usuario {} pidió sus devoluciones pero no tiene un cliente asociado.", usuario);
            return List.of();
        }
        List<PagoADevolverEntity> filas = new ArrayList<>(repository.deReservasDelCliente(cliente));
        filas.addAll(repository.dePedidosDelCliente(cliente));
        return filas.stream()
                .sorted(Comparator.comparing(PagoADevolverEntity::getFechaRegistro,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(mapper::convertToClienteDTO)
                .toList();
    }

    @Transactional
    public PagoADevolverDTO registrarDevolucion(UUID publicId, RegistrarDevolucionDTO dto) {
        PagoADevolverEntity fila = repository.bloquearPorPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Pago a devolver no encontrado", publicId.toString()));

        if (fila.getEstado() == EEstadoDevolucion.DEVUELTO) {
            throw new EntidadExistenteException("Este pago ya figura como devuelto", "PagoADevolverEntity");
        }
        validar(fila, dto);

        ActorActual.Actor actor = actorActual.obtener();
        fila.setEstado(EEstadoDevolucion.DEVUELTO);
        fila.setFechaDevolucion(dto.fecha());
        fila.setMontoDevuelto(dto.monto());
        fila.setMotivoDevolucion(dto.motivo().trim());
        fila.setDevueltoPor(actor.usuario());
        fila.setDevueltoPorEmpleado(actor.empleado());
        fila.setFechaRegistroDevolucion(LocalDateTime.now());
        repository.save(fila);

        log.info("Devolución registrada por {}: pago a devolver {} ({}), ${} el {}.",
                actor.usuario(), publicId, fila.getMotivo(), dto.monto(), dto.fecha());
        avisarAlCliente(fila);
        return mapper.convertToDTO(fila);
    }

    /**
     * Mail al cliente después del commit (C.6c). Los datos se arman acá, dentro de la transacción.
     * Sin cliente (referencia desconocida, pedido para llevar) o sin email: no hay mail, solo una línea en el log.
     */
    private void avisarAlCliente(PagoADevolverEntity fila) {
        PagoADevolverMapper.Origen origen = mapper.origenDe(fila);
        ClienteEntity cliente = origen.cliente();
        if (cliente == null || cliente.getEmail() == null || cliente.getEmail().isBlank()) {
            log.info("Devolución {} registrada sin aviso por mail (sin cliente con email).", fila.getPublicId());
            return;
        }
        boolean online = fila.getPaymentIdMp() != null;
        DatosDevolucionEmail datos = new DatosDevolucionEmail(
                cliente.getNombre(),
                cliente.getEmail(),
                origen.tipo() == PagoADevolverDTO.Origen.PEDIDO ? "Pedido" : "Reserva",
                origen.publicId(),
                fila.getMontoDevuelto(),
                fila.getMonto(),
                fila.getFechaDevolucion(),
                medio(fila.getMetodoPago(), online),
                online);
        notificador.despuesDelCommit("devolución registrada", () -> emailService.devolucionRegistrada(datos));
    }

    /** Cómo se devolvió, en palabras del cliente. Mercado Pago sin id de pago es el posnet. */
    static String medio(MetodoPago metodo, boolean online) {
        if (online) return "Mercado Pago (online)";
        if (metodo == null) return "El mismo medio con que pagaste";
        return switch (metodo) {
            case MERCADO_PAGO -> "Mercado Pago (posnet)";
            case EFECTIVO -> "Efectivo";
            case TARJETA -> "Tarjeta";
            case TRANSFERENCIA -> "Transferencia";
        };
    }

    /** Las anotaciones del DTO ya validan; se repite acá lo que depende de la fila o lo que no cubre @Valid. */
    private static void validar(PagoADevolverEntity fila, RegistrarDevolucionDTO dto) {
        if (dto.fecha() == null || dto.monto() == null || dto.motivo() == null || dto.motivo().isBlank()) {
            throw new DatosInvalidoException("Fecha, monto y motivo son obligatorios", "PagoADevolverEntity");
        }
        if (dto.fecha().isAfter(LocalDate.now())) {
            throw new DatosInvalidoException("La fecha de la devolución no puede ser futura", "PagoADevolverEntity");
        }
        if (fila.getFechaRegistro() != null && dto.fecha().isBefore(fila.getFechaRegistro().toLocalDate())) {
            throw new DatosInvalidoException(
                    "La fecha de la devolución no puede ser anterior a la del pago (" + fila.getFechaRegistro().toLocalDate() + ")",
                    "PagoADevolverEntity");
        }
        if (dto.monto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new DatosInvalidoException("El monto devuelto tiene que ser mayor a 0", "PagoADevolverEntity");
        }
        if (fila.getMonto() != null && dto.monto().compareTo(fila.getMonto()) > 0) {
            throw new DatosInvalidoException(
                    "El monto devuelto no puede superar el monto del pago ($" + fila.getMonto() + ")", "PagoADevolverEntity");
        }
    }
}
