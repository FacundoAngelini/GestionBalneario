package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.SolicitudClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.PedidoCancelacionDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudReservaDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IReservaCobroServicio;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.RecursoResumenDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.SolicitudCancelacionDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaServicio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Solicitud de cancelación de una reserva pagada (ADR 0017).
 *
 * El cliente la pide hasta 48 horas antes de las 00:00 del día de inicio: el plazo se mira al pedirla, no al
 * resolverla. Mientras está pendiente, la reserva sigue vigente. Al aprobarla se anula el cobro (queda para
 * devolver) y se cancela la reserva; rechazar es común a todos los tipos y lo hace {@link SolicitudClienteService}.
 */
@Service
@RequiredArgsConstructor
public class SolicitudCancelacionService {

    private static final String ENTIDAD = "SolicitudCancelacion";
    static final String MOTIVO_ANULACION = "Solicitud de cancelación del cliente aprobada";

    private final SolicitudClienteRepository solicitudRepository;
    private final IReservaServicio reservaServicio;
    private final IReservaCobroServicio cobroServicio;
    private final ActorActual actorActual;

    /** El usuario sale del token: una reserva ajena responde lo mismo que una inexistente. */
    @Transactional(isolation = Isolation.READ_COMMITTED) // tras esperar el bloqueo, ve la solicitud que creó otro pedido
    public SolicitudCancelacionDTO solicitar(String nombreUsuario, UUID reservaPublicId, PedidoCancelacionDTO pedido) {
        List<ReservaEntity> reservas = reservaServicio.bloquearConCocheras(reservaPublicId);
        ReservaEntity reserva = reservas.getFirst();
        if (!esDe(nombreUsuario, reserva)) {
            throw new EntidadNoEncontradaException("La reserva no existe", reservaPublicId.toString());
        }
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        if (reserva.getEstadoReserva() != EReservaEstado.CONFIRMADA
                || pago == null || pago.getEestadoPago() != EestadoPago.PAGADO) {
            throw new AccionInvalidaException("Solo se pide la cancelación de una reserva confirmada y pagada", ENTIDAD);
        }
        List<SolicitudClienteEntity> anteriores =
                solicitudRepository.findByReserva_IdInOrderByIdAsc(List.of(reserva.getId()));
        if (anteriores.stream().anyMatch(SolicitudClienteEntity::estaPendiente)) {
            throw new ConflictoException(
                    "Ya pediste la cancelación de esta reserva. Te vamos a avisar por mail cuando la revisen");
        }
        if (!anteriores.isEmpty()) {
            throw new AccionInvalidaException(
                    "La cancelación de esta reserva ya fue revisada. Consultá en administración", ENTIDAD);
        }
        if (!ReservaServicio.enPlazoParaCancelar(reserva.getFechaInicio(), LocalDateTime.now())) {
            throw new AccionInvalidaException("La cancelación se pide con al menos "
                    + ReservaServicio.HORAS_ANTICIPACION_CANCELACION
                    + " horas de anticipación. Consultá en administración", ENTIDAD);
        }
        if (reservas.size() > 1 && !Boolean.TRUE.equals(pedido.cancelarCocherasAsociadas())) {
            throw new AccionInvalidaException("Hay una cochera que quedaría sin carpa ni sombrilla: "
                    + "hay que confirmar que también se cancele", ENTIDAD);
        }

        String comentario = pedido.comentario() == null || pedido.comentario().isBlank() ? null : pedido.comentario().trim();
        SolicitudClienteEntity solicitud = SolicitudClienteEntity.builder()
                .tipo(ETipoSolicitud.CANCELACION_RESERVA)
                .estado(EEstadoSolicitud.PENDIENTE)
                .cliente(reserva.getCliente())
                .reserva(reserva)
                .fechaSolicitud(LocalDateTime.now())
                .comentario(comentario)
                .build();
        solicitudRepository.save(solicitud);
        return new SolicitudCancelacionDTO(solicitud.getEstado(), solicitud.getFechaSolicitud(), null);
    }

    /**
     * La llama {@link SolicitudClienteService#aprobar} con la solicitud ya bloqueada y pendiente. Si alguna de las
     * cocheras canceladas tenía su propia solicitud pendiente, queda aprobada también.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void aprobar(SolicitudClienteEntity solicitud) {
        List<ReservaEntity> canceladas =
                cobroServicio.cancelarConDevolucion(solicitud.getReserva().getPublicId(), MOTIVO_ANULACION);
        ActorActual.Actor actor = actorActual.obtener();
        solicitudRepository.findByReserva_IdInOrderByIdAsc(canceladas.stream().map(ReservaEntity::getId).toList()).stream()
                .filter(SolicitudClienteEntity::estaPendiente)
                .forEach(s -> {
                    s.resolver(EEstadoSolicitud.APROBADA, actor.usuario(), actor.empleado(), null);
                    solicitudRepository.save(s);
                });
    }

    /** Datos de la reserva para quien revisa la solicitud. */
    @Transactional(readOnly = true)
    public SolicitudReservaDTO detalle(SolicitudClienteEntity solicitud) {
        ReservaEntity reserva = solicitud.getReserva();
        PagoReservaEntity pago = reserva.getPagosReservaaa();
        List<ReservaDTO> cocheras = solicitud.estaPendiente()
                ? reservaServicio.listarCocherasDependientes(reserva.getPublicId()) : List.of();
        double monto = (pago == null ? 0 : pago.getMonto()) + cocheras.stream()
                .filter(c -> c.getCobro() != null)
                .mapToDouble(c -> c.getCobro().monto())
                .sum();
        return new SolicitudReservaDTO(
                reserva.getPublicId(), reserva.getEstadoReserva(), reserva.getFechaInicio(), reserva.getFechaFin(),
                reserva.getRecursos().stream().map(RecursoEntity::getNombre).toList(),
                cocheras.stream().flatMap(c -> c.getRecursosDetalle().stream()).map(RecursoResumenDTO::nombre).toList(),
                monto, pago == null ? null : pago.getMetodoPago());
    }

    private static boolean esDe(String nombreUsuario, ReservaEntity reserva) {
        UsuarioEntity usuario = reserva.getCliente().getUsuario();
        return usuario != null && usuario.getCredencial() != null
                && usuario.getCredencial().getNombreUsuario().equals(nombreUsuario);
    }
}
