package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.*;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.FotoDniSolicitudRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudClienteDTO;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Solicitudes de los clientes: reactivación de una cuenta dada de baja (G.2), cambio de DNI (G.3) y
 * cancelación de una reserva pagada (ADR 0017).
 *
 * Pedir la reactivación exige usuario y contraseña. Usuario inexistente y contraseña incorrecta responden
 * exactamente lo mismo que el login, así nadie sin las credenciales sabe si la cuenta existe.
 * Aprobar una reactivación usa la de la ficha ({@link ClienteGestionService#reactivar}); aprobar un cambio
 * de DNI, {@link SolicitudCambioDniService#aprobar}; aprobar una cancelación,
 * {@link SolicitudCancelacionService#aprobar}. Rechazar es común: con motivo, mail y, en un cambio
 * de DNI, borrado de las fotos en la misma transacción.
 */
@Service
@RequiredArgsConstructor
public class SolicitudClienteService {

    /** Con esta cantidad de solicitudes rechazadas en la ventana, no se aceptan nuevas. */
    static final int MAXIMO_RECHAZADAS = 3;
    static final int DIAS_VENTANA_RECHAZOS = 30;
    private static final int MAX_RESULTADOS = 200;

    /** Hash para comparar cuando el usuario no existe: así tarda lo mismo que con una cuenta real. */
    private volatile String hashFicticio;

    private final CredencialRepositorio credencialRepositorio;
    private final ClientesRepository clienteRepository;
    private final SolicitudClienteRepository solicitudRepository;
    private final PasswordEncoder passwordEncoder;
    private final ClienteGestionService clienteGestionService;
    private final ClienteAuditoria auditoria;
    private final ActorActual actorActual;
    private final Notificador notificador;
    private final EmailService emailService;
    private final SolicitudCambioDniService cambioDniService;
    private final SolicitudCancelacionService cancelacionService;
    private final FotoDniSolicitudRepository fotoRepository;

    // ---- Pedido del cliente (público) ----

    @Transactional
    public void solicitarReactivacion(String nombreUsuario, String contrasenia, String comentario) {
        CredencialEntity credencial = verificarCredenciales(nombreUsuario, contrasenia);

        ClienteEntity cliente = Optional.ofNullable(credencial.getUsuario())
                .map(UsuarioEntity::getCliente)
                .orElseThrow(() -> new AccionInvalidaException(
                        "Esta cuenta no puede pedir la reactivación desde acá. Comunicate con el administrador", "SolicitudCliente"));

        // Bloqueo: dos pedidos simultáneos de la misma cuenta no crean dos pendientes
        cliente = clienteRepository.bloquearPorId(cliente.getId()).orElse(cliente);

        if (cliente.isEstado()) {
            throw new AccionInvalidaException("Tu cuenta ya está activa: podés ingresar", "SolicitudCliente");
        }
        if (solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(
                cliente.getId(), ETipoSolicitud.REACTIVACION, EEstadoSolicitud.PENDIENTE).isPresent()) {
            throw new ConflictoException(
                    "Ya tenés una solicitud de reactivación pendiente. Te vamos a avisar por mail cuando la revisen");
        }
        long rechazadas = solicitudRepository.countByCliente_IdAndTipoAndEstadoAndFechaResolucionAfter(
                cliente.getId(), ETipoSolicitud.REACTIVACION, EEstadoSolicitud.RECHAZADA,
                LocalDateTime.now().minusDays(DIAS_VENTANA_RECHAZOS));
        if (rechazadas >= MAXIMO_RECHAZADAS) {
            throw new AccionInvalidaException(
                    "Alcanzaste el límite de solicitudes rechazadas. Comunicate con el balneario", "SolicitudCliente");
        }

        String texto = comentario == null || comentario.isBlank() ? null : comentario.trim();
        solicitudRepository.save(SolicitudClienteEntity.builder()
                .tipo(ETipoSolicitud.REACTIVACION)
                .estado(EEstadoSolicitud.PENDIENTE)
                .cliente(cliente)
                .fechaSolicitud(LocalDateTime.now())
                .comentario(texto)
                .build());
        auditoria.registrarComo(cliente, EAccionCliente.SOLICITUD_REACTIVACION, credencial.getNombreUsuario(),
                texto, "Solicitud de reactivación desde el ingreso");
    }

    /** Mismo error que el login (401 "Usuario o contraseña incorrecta") para usuario inexistente o contraseña mal. */
    private CredencialEntity verificarCredenciales(String nombreUsuario, String contrasenia) {
        Optional<CredencialEntity> credencial = credencialRepositorio.findByNombreUsuario(nombreUsuario);
        if (credencial.isEmpty()) {
            passwordEncoder.matches(contrasenia, hashFicticio());
            throw new BadCredentialsException("Usuario o contraseña incorrecta");
        }
        if (!passwordEncoder.matches(contrasenia, credencial.get().getContrasenia())) {
            throw new BadCredentialsException("Usuario o contraseña incorrecta");
        }
        return credencial.get();
    }

    private String hashFicticio() {
        if (hashFicticio == null) {
            hashFicticio = passwordEncoder.encode("usuario-inexistente-" + UUID.randomUUID());
        }
        return hashFicticio;
    }

    // ---- Revisión del personal ----

    @Transactional(readOnly = true)
    public List<SolicitudClienteDTO> listar(EEstadoSolicitud estado, ETipoSolicitud tipo) {
        return solicitudRepository.buscar(estado, tipo, PageRequest.of(0, MAX_RESULTADOS)).stream()
                .map(this::aDto)
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED) // la cancelación bloquea y relee la reserva y sus cocheras
    public SolicitudClienteDTO aprobar(UUID id) {
        SolicitudClienteEntity solicitud = bloquearPendiente(id);
        if (solicitud.getTipo() == ETipoSolicitud.CAMBIO_DNI) {
            // Cambia el DNI, deja aprobada la solicitud, borra las fotos, audita y programa el mail
            cambioDniService.aprobar(solicitud);
            return aDto(solicitud);
        }
        if (solicitud.getTipo() == ETipoSolicitud.CANCELACION_RESERVA) {
            // Anula el cobro (queda para devolver), cancela la reserva, audita y programa los mails
            cancelacionService.aprobar(solicitud);
            return aDto(solicitud);
        }
        ClienteEntity cliente = solicitud.getCliente();
        if (cliente.isEstado()) {
            throw new ConflictoException("El cliente ya está activo. Rechazá la solicitud indicando que ya puede ingresar");
        }
        // Reactiva, audita, deja aprobada esta solicitud y programa el mail de cuenta reactivada
        clienteGestionService.reactivar(cliente, "Solicitud del cliente aprobada",
                "Cuenta reactivada por solicitud del cliente");
        return aDto(solicitud);
    }

    @Transactional
    public SolicitudClienteDTO rechazar(UUID id, String motivo) {
        SolicitudClienteEntity solicitud = bloquearPendiente(id);
        String texto = motivo.trim();
        ActorActual.Actor actor = actorActual.obtener();
        solicitud.resolver(EEstadoSolicitud.RECHAZADA, actor.usuario(), actor.empleado(), texto);
        solicitudRepository.save(solicitud);

        ClienteEntity cliente = solicitud.getCliente();
        DatosSolicitudEmail datos = new DatosSolicitudEmail(
                cliente.getEmail(), cliente.getNombre(), nombreUsuario(cliente), texto);
        if (solicitud.getTipo() == ETipoSolicitud.CAMBIO_DNI) {
            // Las fotos se borran en esta misma transacción: si algo falla, no se resuelve ni se borra nada
            fotoRepository.borrarDeLaSolicitud(solicitud.getId());
            auditoria.registrar(cliente, EAccionCliente.SOLICITUD_RECHAZADA, texto, "Solicitud de cambio de DNI rechazada");
            notificador.despuesDelCommit("solicitud de cambio de DNI rechazada",
                    () -> emailService.solicitudCambioDniRechazada(datos));
        } else if (solicitud.getTipo() == ETipoSolicitud.CANCELACION_RESERVA) {
            // La reserva no se toca: sigue como estaba
            DatosReservaEmail datosReserva = DatosReservaEmail.de(solicitud.getReserva());
            auditoria.registrar(cliente, EAccionCliente.SOLICITUD_RECHAZADA, texto, "Solicitud de cancelación de la reserva "
                    + datosReserva.codigo().toString().substring(0, 8) + " rechazada");
            notificador.despuesDelCommit("solicitud de cancelación rechazada",
                    () -> emailService.solicitudCancelacionRechazada(datosReserva, texto));
        } else {
            auditoria.registrar(cliente, EAccionCliente.SOLICITUD_RECHAZADA, texto, "Solicitud de reactivación rechazada");
            notificador.despuesDelCommit("solicitud de reactivación rechazada",
                    () -> emailService.solicitudReactivacionRechazada(datos));
        }
        return aDto(solicitud);
    }

    private SolicitudClienteEntity bloquearPendiente(UUID id) {
        SolicitudClienteEntity solicitud = solicitudRepository.bloquearPorPublicId(id)
                .orElseThrow(() -> new EntidadNoEncontradaException("Solicitud no encontrada: " + id, "SolicitudCliente"));
        if (!solicitud.estaPendiente()) {
            throw new ConflictoException("La solicitud ya fue resuelta. Actualizá el listado");
        }
        return solicitud;
    }

    private SolicitudClienteDTO aDto(SolicitudClienteEntity s) {
        ClienteEntity c = s.getCliente();
        String revisor = s.getRevisor() != null
                ? s.getRevisor().getNombre() + " " + s.getRevisor().getApellido()
                : s.getRevisorUsuario();
        return new SolicitudClienteDTO(
                s.getPublicId(), s.getTipo(), s.getEstado(), s.getFechaSolicitud(), s.getComentario(),
                c.getPublicId(), c.getNombre(), c.getApellido(), c.getDni(), c.getEmail(), nombreUsuario(c),
                c.isEstado(), s.getFechaResolucion(), revisor, s.getMotivoRechazo(), s.getDniSolicitado(),
                // Las fotos existen solo mientras el cambio de DNI está pendiente: al resolverlo se borran
                s.getTipo() == ETipoSolicitud.CAMBIO_DNI && s.estaPendiente(),
                s.getTipo() == ETipoSolicitud.CANCELACION_RESERVA ? cancelacionService.detalle(s) : null);
    }

    private static String nombreUsuario(ClienteEntity cliente) {
        return cliente.getUsuario() != null && cliente.getUsuario().getCredencial() != null
                ? cliente.getUsuario().getCredencial().getNombreUsuario() : null;
    }
}
