package com.Gestion.MiBalnearioGestion.Clientes.Service;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.*;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.FotoDniSolicitudRepository;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.SolicitudClienteRepository;
import com.Gestion.MiBalnearioGestion.Clientes.dto.FotoDniDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudCambioDniDTO;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ValidadorImagen;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Solicitud de cambio de DNI (G.3, ADR 0016).
 *
 * El cliente logueado sube el número nuevo y las fotos del frente y del dorso. Las fotos son un dato sensible:
 * se guardan en la base ({@link FotoDniSolicitudEntity}), solo las leen ADMIN, GERENTE y ADMINISTRACION
 * (el @PreAuthorize está en el controlador) y se borran en la misma transacción que resuelve la solicitud.
 * Rechazar es común a todos los tipos y lo hace {@link SolicitudClienteService}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SolicitudCambioDniService {

    static final int DNI_MINIMO = 1_000_000;
    static final int DNI_MAXIMO = 99_999_999;
    static final int MAX_COMENTARIO = 300;
    private static final String ENTIDAD = "SolicitudCambioDni";

    static final ValidadorImagen.Textos TEXTOS_FRENTE = new ValidadorImagen.Textos(
            "la foto del frente del DNI", "la foto del frente", "la foto del frente");
    static final ValidadorImagen.Textos TEXTOS_DORSO = new ValidadorImagen.Textos(
            "la foto del dorso del DNI", "la foto del dorso", "la foto del dorso");

    private final ClientesRepository clienteRepository;
    private final SolicitudClienteRepository solicitudRepository;
    private final FotoDniSolicitudRepository fotoRepository;
    private final ClienteAuditoria auditoria;
    private final ActorActual actorActual;
    private final Notificador notificador;
    private final EmailService emailService;

    // ---- Pedido del cliente ----

    @Transactional
    public SolicitudCambioDniDTO solicitar(String nombreUsuario, Integer dni, String comentario,
                                           MultipartFile frente, MultipartFile dorso) {
        ClienteEntity cliente = clienteDe(nombreUsuario);
        validarFormato(dni);
        String texto = comentario == null || comentario.isBlank() ? null : comentario.trim();
        if (texto != null && texto.length() > MAX_COMENTARIO) {
            throw new DatosInvalidoException("el comentario puede tener hasta 300 caracteres", ENTIDAD);
        }
        // Las fotos se validan antes de bloquear nada: tipo real por firma y hasta 5 MB cada una
        ValidadorImagen.ImagenValidada fotoFrente = ValidadorImagen.leerYValidar(frente, ENTIDAD, TEXTOS_FRENTE);
        ValidadorImagen.ImagenValidada fotoDorso = ValidadorImagen.leerYValidar(dorso, ENTIDAD, TEXTOS_DORSO);

        // Bloqueo: dos pedidos simultáneos del mismo cliente no crean dos pendientes
        cliente = clienteRepository.bloquearPorId(cliente.getId()).orElse(cliente);

        if (!cliente.isEstado()) {
            throw new AccionInvalidaException("Tu cuenta está dada de baja", ENTIDAD);
        }
        if (cliente.getDni() == dni) {
            throw new AccionInvalidaException("Ese ya es el DNI de tu cuenta", ENTIDAD);
        }
        if (solicitudRepository.findFirstByCliente_IdAndTipoAndEstado(
                cliente.getId(), ETipoSolicitud.CAMBIO_DNI, EEstadoSolicitud.PENDIENTE).isPresent()) {
            throw new ConflictoException(
                    "Ya tenés una solicitud de cambio de DNI pendiente. Te vamos a avisar por mail cuando la revisen");
        }
        if (dniEnUsoPorOtro(dni, cliente)) {
            throw new ConflictoException("Ese DNI ya está registrado en otra cuenta. Comunicate con el balneario");
        }

        LocalDateTime ahora = LocalDateTime.now();
        SolicitudClienteEntity solicitud = solicitudRepository.save(SolicitudClienteEntity.builder()
                .tipo(ETipoSolicitud.CAMBIO_DNI)
                .estado(EEstadoSolicitud.PENDIENTE)
                .cliente(cliente)
                .fechaSolicitud(ahora)
                .comentario(texto)
                .dniSolicitado(dni)
                .build());
        fotoRepository.save(foto(solicitud, ELadoDni.FRENTE, fotoFrente, ahora));
        fotoRepository.save(foto(solicitud, ELadoDni.DORSO, fotoDorso, ahora));

        // Sin el número en la auditoría, igual que los demás cambios de datos: queda en la solicitud
        auditoria.registrar(cliente, EAccionCliente.SOLICITUD_CAMBIO_DNI, texto, "Solicitud de cambio de DNI desde el perfil");
        return aDto(solicitud);
    }

    /** La última solicitud de cambio de DNI del cliente, si tiene alguna. */
    @Transactional(readOnly = true)
    public Optional<SolicitudCambioDniDTO> ultima(String nombreUsuario) {
        ClienteEntity cliente = clienteDe(nombreUsuario);
        return solicitudRepository
                .findFirstByCliente_IdAndTipoOrderByFechaSolicitudDescIdDesc(cliente.getId(), ETipoSolicitud.CAMBIO_DNI)
                .map(this::aDto);
    }

    // ---- Revisión del personal ----

    /** Una foto de una solicitud pendiente. Resuelta, las fotos ya no existen: 404. */
    @Transactional(readOnly = true)
    public FotoDniDTO foto(UUID solicitudId, ELadoDni lado) {
        SolicitudClienteEntity solicitud = solicitudRepository.findByPublicId(solicitudId)
                .filter(s -> s.getTipo() == ETipoSolicitud.CAMBIO_DNI)
                .orElseThrow(() -> new EntidadNoEncontradaException("Solicitud no encontrada: " + solicitudId, ENTIDAD));
        if (!solicitud.estaPendiente()) {
            throw new EntidadNoEncontradaException("las fotos se borraron al resolver la solicitud", ENTIDAD);
        }
        FotoDniSolicitudEntity foto = fotoRepository.findBySolicitud_PublicIdAndLado(solicitudId, lado)
                .orElseThrow(() -> new EntidadNoEncontradaException("la solicitud no tiene esa foto", ENTIDAD));
        // Quién vio un documento de identidad: solo en el log, sin datos del documento
        log.info("Foto del DNI ({}) de la solicitud {} vista por {}", lado, solicitudId, actorActual.obtener().usuario());
        return new FotoDniDTO(foto.getContenido(), foto.getTipoContenido());
    }

    /**
     * Aprueba un cambio de DNI. La llama {@link SolicitudClienteService#aprobar} con la solicitud ya bloqueada
     * y pendiente. Vuelve a validar el formato y que ningún otro cliente use el número.
     */
    @Transactional
    public void aprobar(SolicitudClienteEntity solicitud) {
        ClienteEntity cliente = clienteRepository.bloquearPorId(solicitud.getCliente().getId())
                .orElse(solicitud.getCliente());
        if (!cliente.isEstado()) {
            throw new ConflictoException("El cliente está dado de baja. Rechazá la solicitud");
        }
        Integer nuevo = solicitud.getDniSolicitado();
        if (nuevo == null || nuevo < DNI_MINIMO || nuevo > DNI_MAXIMO) {
            throw new ConflictoException("El DNI pedido no es válido. Rechazá la solicitud indicando el motivo");
        }
        if (cliente.getDni() == nuevo) {
            throw new ConflictoException("El cliente ya tiene ese DNI. Rechazá la solicitud indicándolo");
        }
        if (dniEnUsoPorOtro(nuevo, cliente)) {
            throw new ConflictoException("Ese DNI ya lo usa otra cuenta de cliente. Rechazá la solicitud indicando el motivo");
        }

        int anterior = cliente.getDni();
        cliente.setDni(nuevo);
        clienteRepository.save(cliente);

        ActorActual.Actor actor = actorActual.obtener();
        solicitud.setDniAnterior(anterior);
        solicitud.resolver(EEstadoSolicitud.APROBADA, actor.usuario(), actor.empleado(), null);
        solicitudRepository.save(solicitud);
        fotoRepository.borrarDeLaSolicitud(solicitud.getId());

        auditoria.registrar(cliente, EAccionCliente.DNI_CAMBIADO, null, "DNI cambiado por solicitud del cliente");
        DatosSolicitudEmail datos = new DatosSolicitudEmail(
                cliente.getEmail(), cliente.getNombre(), nombreUsuario(cliente), null);
        notificador.despuesDelCommit("cambio de DNI aprobado", () -> emailService.cambioDniAprobado(datos));
    }

    // ---- Auxiliares ----

    private ClienteEntity clienteDe(String nombreUsuario) {
        return clienteRepository.findByUsuario_Credencial_NombreUsuario(nombreUsuario)
                .orElseThrow(() -> new EntidadNoEncontradaException("Tu cuenta no tiene una ficha de cliente", ENTIDAD));
    }

    private static void validarFormato(Integer dni) {
        if (dni == null) {
            throw new DatosInvalidoException("el DNI es obligatorio", ENTIDAD);
        }
        if (dni < DNI_MINIMO || dni > DNI_MAXIMO) {
            throw new DatosInvalidoException("el DNI debe tener 7 u 8 dígitos", ENTIDAD);
        }
    }

    private boolean dniEnUsoPorOtro(int dni, ClienteEntity cliente) {
        return clienteRepository.findByDni(dni).filter(otro -> !otro.getId().equals(cliente.getId())).isPresent();
    }

    private static FotoDniSolicitudEntity foto(SolicitudClienteEntity solicitud, ELadoDni lado,
                                               ValidadorImagen.ImagenValidada imagen, LocalDateTime fecha) {
        return FotoDniSolicitudEntity.builder()
                .solicitud(solicitud)
                .lado(lado)
                .tipoContenido(imagen.tipoContenido())
                .tamanio(imagen.contenido().length)
                .contenido(imagen.contenido())
                .fechaSubida(fecha)
                .build();
    }

    private SolicitudCambioDniDTO aDto(SolicitudClienteEntity s) {
        return new SolicitudCambioDniDTO(s.getPublicId(), s.getEstado(), s.getDniSolicitado(),
                s.getFechaSolicitud(), s.getFechaResolucion(), s.getMotivoRechazo());
    }

    private static String nombreUsuario(ClienteEntity cliente) {
        return cliente.getUsuario() != null && cliente.getUsuario().getCredencial() != null
                ? cliente.getUsuario().getCredencial().getNombreUsuario() : null;
    }
}
