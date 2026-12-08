package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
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
import java.util.List;
import java.util.UUID;

/**
 * Pagos a devolver (C.6). No hay reembolso por la API de Mercado Pago: la devolución se hace a mano (panel de
 * Mercado Pago o caja) y acá se registra con fecha, monto, motivo y quién la hizo. Solo ADMIN y GERENTE
 * (lo controla el @PreAuthorize del controlador).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PagoADevolverService {

    private final IPagoADevolverRepository repository;
    private final PagoADevolverMapper mapper;
    private final ActorActual actorActual;

    /** PENDIENTE: del más viejo al más nuevo. DEVUELTO: la devolución más reciente primero. */
    @Transactional(readOnly = true)
    public List<PagoADevolverDTO> listar(EEstadoDevolucion estado) {
        List<PagoADevolverEntity> filas = estado == EEstadoDevolucion.DEVUELTO
                ? repository.findByEstadoOrderByFechaRegistroDevolucionDesc(EEstadoDevolucion.DEVUELTO)
                : repository.findByEstadoOrderByFechaRegistroAsc(EEstadoDevolucion.PENDIENTE);
        return filas.stream().map(mapper::convertToDTO).toList();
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
        return mapper.convertToDTO(fila);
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
