
package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.dto.ClienteRequest;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosTicketEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosCobroEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosDevolucionEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPagoADevolverEmail;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPedidoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosUsuarioOlvidadoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosBienvenidaClienteEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosCuentaClienteEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosEmpleadoEmail;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.from}")
    private String mailFrom;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    /** Ruta del frontend que recibe el token de recuperación (auth.routes.ts). */
    static final String RUTA_RESTABLECER_CONTRASENIA = "/auth/restablecer-contrasenia";

    @FunctionalInterface
    private interface AccionEmail {
        void ejecutar() throws Exception;
    }

    // =========================================================
    // MÉTODOS COMUNES
    // =========================================================

    private CompletableFuture<Void> ejecutarEmail(
            String destinatario,
            String tipo,
            AccionEmail accion
    ) {
        try {
            accion.ejecutar();

            log.info("Email {} enviado a: {}", tipo, destinatario);

            return CompletableFuture.completedFuture(null);

        } catch (Exception e) {
            log.error(
                    "Error al enviar email {} a: {}",
                    tipo,
                    destinatario,
                    e
            );

            return CompletableFuture.failedFuture(e);
        }
    }


    private void enviarEmail(
            String destinatario,
            String asunto,
            String html,
            String textoPlano
    ) throws Exception {

        MimeMessage mensaje = mailSender.createMimeMessage();

        MimeMessageHelper helper = new MimeMessageHelper(
                mensaje,
                true,
                StandardCharsets.UTF_8.name()
        );

        helper.setFrom(mailFrom);
        helper.setTo(destinatario);
        helper.setSubject(asunto);

        // Envía una alternativa de texto plano y otra HTML.
        helper.setText(textoPlano, html);

        mailSender.send(mensaje);
    }


    private void enviarPlantilla(
            String destinatario,
            String asunto,
            String preheader,
            String titulo,
            String subtitulo,
            String saludo,
            String introduccion,
            List<EmailHtml.Dato> datos,
            String textoBoton,
            String urlBoton,
            String advertencia,
            String textoPlano
    ) throws Exception {

        String html = EmailHtml.crear(
                preheader,
                titulo,
                subtitulo,
                saludo,
                introduccion,
                datos,
                textoBoton,
                urlBoton,
                advertencia
        );

        enviarEmail(
                destinatario,
                asunto,
                html,
                textoPlano
        );
    }


    private List<EmailHtml.Dato> datosPedido(DatosPedidoEmail p) {
        List<EmailHtml.Dato> datos = new ArrayList<>();

        datos.add(new EmailHtml.Dato("Código de pedido", String.valueOf(p.codigo())));
        datos.add(new EmailHtml.Dato("Fecha", String.valueOf(p.fecha())));
        datos.add(new EmailHtml.Dato("Tipo de pedido", p.tipo()));
        datos.add(new EmailHtml.Dato("Productos", p.productos()));

        return datos;
    }

    // =========================================================
    // BIENVENIDA
    // =========================================================

    @Async("emailExecutor")
    public CompletableFuture<Void> BienvenidaCliente(ClienteRequest cliente) {

        return ejecutarEmail(
                cliente.getEmail(),
                "de bienvenida a cliente",
                () -> enviarPlantilla(
                        cliente.getEmail(),
                        "Te damos la bienvenida a ARENA",
                        "Tu cuenta ya está creada.",
                        "¡Bienvenido a ARENA!",
                        "Tu experiencia en el balneario empieza acá.",
                        "¡Hola, " + cliente.getNombre() + "!",
                        "Tu cuenta fue creada correctamente. Ya podés ingresar al sistema y comenzar a disfrutar de nuestros servicios.",
                        List.of(
                                new EmailHtml.Dato(
                                        "Nombre",
                                        cliente.getNombre()
                                ),
                                new EmailHtml.Dato(
                                        "Correo electrónico",
                                        cliente.getEmail()
                                )
                        ),
                        null,
                        null,
                        null,
                        "¡Hola, " + cliente.getNombre() + "!\n\n"
                                + "Te damos la bienvenida a ARENA. "
                                + "Tu cuenta fue creada correctamente.\n\n"
                                + "Gracias por elegirnos."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> BienvenidaClienteRegistro(DatosBienvenidaClienteEmail cliente) {

        return ejecutarEmail(
                cliente.email(),
                "de bienvenida a cliente registrado",
                () -> enviarPlantilla(
                        cliente.email(),
                        "Te damos la bienvenida a ARENA",
                        "Tu cuenta ya está creada.",
                        "¡Bienvenido a ARENA!",
                        "Tu experiencia en el balneario empieza acá.",
                        "¡Hola, " + cliente.nombre() + "!",
                        "Tu registro se completó correctamente. Ya podés ingresar al sistema y consultar nuestros servicios.",
                        List.of(
                                new EmailHtml.Dato(
                                        "Nombre",
                                        cliente.nombre()
                                ),
                                new EmailHtml.Dato(
                                        "Correo electrónico",
                                        cliente.email()
                                )
                        ),
                        null,
                        null,
                        null,
                        "¡Hola, " + cliente.nombre() + "!\n\n"
                                + "Tu registro en ARENA se completó correctamente.\n\n"
                                + "Gracias por elegirnos."
                )
        );
    }

    // =========================================================
    // CUENTA DE EMPLEADO: ALTA, BAJA, REACTIVACIÓN Y CAMBIO DE ESTADO
    // =========================================================

    /** Coincide con el corte de sesiones (JwtAuthenticationFilter): el token anterior al cambio deja de valer. */
    static final String AVISO_APLICACION_ESTADO =
            "El cambio se aplica de inmediato: si tenías la sesión abierta, vas a tener que volver a ingresar.";

    /** La contraseña nunca viaja en el mail: la conoce quien dio el alta y el empleado puede restablecerla. */
    @Async("emailExecutor")
    public CompletableFuture<Void> bienvenidaEmpleado(DatosEmpleadoEmail d) {
        String link = linkIngreso();
        String introduccion = "Tu cuenta de empleado fue creada. Ya podés ingresar al sistema con tu usuario.";
        String advertencia = "Si no recordás tu contraseña, podés restablecerla desde la pantalla de ingreso.";

        return ejecutarEmail(
                d.email(),
                "de bienvenida a empleado",
                () -> enviarPlantilla(
                        d.email(),
                        "Bienvenido al equipo de ARENA",
                        "Te damos la bienvenida al equipo.",
                        "¡Bienvenido al equipo!",
                        "Tu cuenta de empleado ya está disponible.",
                        "¡Hola, " + d.nombre() + "!",
                        introduccion,
                        datosEmpleado(d),
                        "INGRESAR",
                        link,
                        advertencia,
                        "¡Hola, " + d.nombre() + "!\n\n"
                                + introduccion + "\n\n"
                                + textoPlanoEmpleado(d) + "\n"
                                + "Para ingresar: " + link + "\n\n"
                                + advertencia
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> empleadoDadoDeBaja(DatosEmpleadoEmail d) {
        String introduccion = "Te informamos que tu cuenta de empleado fue dada de baja. Ya no vas a poder ingresar con ella.";
        String advertencia = "Si creés que es un error, comunicate con el balneario.";

        return ejecutarEmail(
                d.email(),
                "de baja de empleado",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu cuenta de empleado de ARENA fue dada de baja",
                        "Actualización sobre tu cuenta.",
                        "Cuenta dada de baja",
                        "Tu cuenta ya no está activa.",
                        "Hola, " + d.nombre() + ".",
                        introduccion,
                        datosEmpleado(d),
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + textoPlanoEmpleado(d) + "\n"
                                + advertencia
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> empleadoReactivado(DatosEmpleadoEmail d) {
        String link = linkIngreso();
        String introduccion = "Tu cuenta de empleado fue reactivada. Ya podés ingresar con tu usuario de siempre.";
        String advertencia = "Si no recordás tu contraseña, podés restablecerla desde la pantalla de ingreso.";

        return ejecutarEmail(
                d.email(),
                "de reactivación de empleado",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu cuenta de empleado de ARENA está activa de nuevo",
                        "Ya podés volver a ingresar.",
                        "Cuenta reactivada",
                        "Te damos la bienvenida de nuevo.",
                        "Hola, " + d.nombre() + ".",
                        introduccion,
                        datosEmpleado(d),
                        "INGRESAR",
                        link,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + textoPlanoEmpleado(d) + "\n"
                                + "Para ingresar: " + link + "\n\n"
                                + advertencia
                )
        );
    }

    /**
     * Cambio entre ACTIVO, SUSPENDIDO, VACACIONES y LICENCIA (la baja y la reactivación tienen su propio mail).
     * El motivo no se incluye: queda solo en el historial.
     */
    @Async("emailExecutor")
    public CompletableFuture<Void> estadoEmpleadoCambiado(DatosEmpleadoEmail d, EEstadoEmpleado nuevo) {
        String etiqueta = etiquetaEstado(nuevo);
        String introduccion = nuevo == EEstadoEmpleado.ACTIVO
                ? "Tu estado volvió a Activo: recuperás el acceso que corresponde a tu función. " + AVISO_APLICACION_ESTADO
                : "Tu estado cambió a " + etiqueta + ". Mientras dure, solo vas a poder ver tu perfil y tu historial. "
                        + AVISO_APLICACION_ESTADO;
        String advertencia = "Si tenés dudas sobre este cambio, comunicate con el balneario.";

        List<EmailHtml.Dato> datos = new ArrayList<>(datosEmpleado(d));
        datos.add(new EmailHtml.Dato("Estado", etiqueta));

        return ejecutarEmail(
                d.email(),
                "de cambio de estado de empleado",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu estado en ARENA cambió a " + etiqueta,
                        "Actualización sobre tu cuenta.",
                        "Estado actualizado",
                        "Ahora figurás como " + etiqueta + ".",
                        "Hola, " + d.nombre() + ".",
                        introduccion,
                        datos,
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + textoPlanoEmpleado(d)
                                + "Estado: " + etiqueta + "\n\n"
                                + advertencia
                )
        );
    }

    private String linkIngreso() {
        return frontendUrl.replaceAll("/+$", "");
    }

    private List<EmailHtml.Dato> datosEmpleado(DatosEmpleadoEmail d) {
        return List.of(
                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                new EmailHtml.Dato("Función", d.funcion()),
                new EmailHtml.Dato("Sector", d.sector())
        );
    }

    private String textoPlanoEmpleado(DatosEmpleadoEmail d) {
        return "Usuario: " + d.nombreUsuario() + "\n"
                + "Función: " + d.funcion() + "\n"
                + "Sector: " + d.sector() + "\n";
    }

    private static String etiquetaEstado(EEstadoEmpleado estado) {
        return switch (estado) {
            case ACTIVO -> "Activo";
            case INACTIVO -> "Inactivo";
            case SUSPENDIDO -> "Suspendido";
            case VACACIONES -> "Vacaciones";
            case LICENCIA -> "Licencia";
        };
    }

    // =========================================================
    // RESERVAS
    // =========================================================

    @Async("emailExecutor")
    public CompletableFuture<Void> cancelacionReserva(DatosReservaEmail r) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de cancelación de reserva",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Actualización de tu reserva",
                        "Te informamos sobre el estado de tu reserva.",
                        "Tu reserva fue cancelada",
                        "La operación se registró correctamente.",
                        "Hola, " + r.clienteNombre() + ".",
                        "Te confirmamos que la reserva indicada a continuación fue cancelada.",
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado", r.estado()),
                                new EmailHtml.Dato("Monto", "$" + r.montoTotal()),
                                new EmailHtml.Dato("Desde", String.valueOf(r.desde())),
                                new EmailHtml.Dato("Hasta", String.valueOf(r.hasta())),
                                new EmailHtml.Dato("Recursos", r.recursos())
                        ),
                        null,
                        null,
                        null,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + "Tu reserva fue cancelada.\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Monto: $" + r.montoTotal() + "\n"
                                + "Desde: " + r.desde() + "\n"
                                + "Hasta: " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos()
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> confirmacionReserva(DatosReservaEmail r, String urlMercadoPago) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de reserva pendiente",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Completá el pago de tu reserva",
                        "Tu reserva fue generada correctamente.",
                        "Tu reserva está pendiente",
                        "Solo falta completar el pago para confirmar tu lugar.",
                        "¡Hola, " + r.clienteNombre() + "!",
                        "Generamos tu reserva correctamente. Revisá los datos y completá el pago mediante Mercado Pago.",
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Fecha de inicio", String.valueOf(r.desde())),
                                new EmailHtml.Dato("Fecha de finalización", String.valueOf(r.hasta())),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Total a pagar", "$" + r.montoTotal())
                        ),
                        "PAGAR CON MERCADO PAGO",
                        urlMercadoPago,
                        "Importante: tenés 15 minutos para completar el pago. Si no se acredita dentro de ese plazo, la reserva será cancelada automáticamente.",
                        "¡Hola, " + r.clienteNombre() + "!\n\n"
                                + "Tu reserva fue generada correctamente y está pendiente de pago.\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Desde: " + r.desde() + "\n"
                                + "Hasta: " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos() + "\n"
                                + "Total: $" + r.montoTotal() + "\n\n"
                                + "Completá el pago en este enlace:\n"
                                + urlMercadoPago + "\n\n"
                                + "Tenés 15 minutos para pagar."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> confirmacionPagoReserva(DatosReservaEmail r, DatosTicketEmail t) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de pago de reserva",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Pago confirmado: tu reserva está lista",
                        "Recibimos tu pago correctamente.",
                        "¡Tu reserva está confirmada!",
                        "El pago fue registrado correctamente.",
                        "¡Hola, " + r.clienteNombre() + "!",
                        "Ya está todo listo. Te compartimos los datos de tu comprobante y de tu reserva.",
                        List.of(
                                new EmailHtml.Dato("Número de ticket", String.valueOf(t.id())),
                                new EmailHtml.Dato("Fecha de pago", String.valueOf(t.fecha())),
                                new EmailHtml.Dato("Monto abonado", "$" + t.total()),
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado", r.estado()),
                                new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()),
                                new EmailHtml.Dato("Recursos", r.recursos())
                        ),
                        null,
                        null,
                        "¡Listo! Tu pago fue confirmado. Te esperamos para disfrutar del verano.",
                        "¡Hola, " + r.clienteNombre() + "!\n\n"
                                + "Confirmamos que recibimos tu pago.\n\n"
                                + "Ticket: " + t.id() + "\n"
                                + "Fecha de pago: " + t.fecha() + "\n"
                                + "Monto: $" + t.total() + "\n"
                                + "Reserva: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Período: " + r.desde() + " al " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos()
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> solicitudReservaRecibida(DatosReservaEmail r) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de solicitud de reserva recibida",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Recibimos tu reserva",
                        "La pagás al llegar al balneario.",
                        "Tu reserva está pendiente de pago",
                        "Pagás al llegar: en efectivo, con tarjeta o con Mercado Pago.",
                        "¡Hola, " + r.clienteNombre() + "!",
                        "Recibimos tu reserva. La abonás en el balneario al llegar, en efectivo, con tarjeta o con Mercado Pago (posnet).",
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Desde", String.valueOf(r.desde())),
                                new EmailHtml.Dato("Hasta", String.valueOf(r.hasta())),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Total", "$" + r.montoTotal())
                        ),
                        null,
                        null,
                        "Si no te presentás a pagar el día de inicio, la reserva vence al terminar ese día y los recursos se liberan.",
                        "¡Hola, " + r.clienteNombre() + "!\n\n"
                                + "Recibimos tu reserva. La pagás al llegar al balneario.\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Desde: " + r.desde() + "\n"
                                + "Hasta: " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos() + "\n"
                                + "Total: $" + r.montoTotal() + "\n\n"
                                + "Si no te presentás a pagar el día de inicio, vence al terminar ese día."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> reservaConfirmada(DatosReservaEmail r) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de reserva confirmada",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "¡Tu reserva está confirmada!",
                        "Ya tenés tu lugar asegurado.",
                        "Tu reserva está confirmada",
                        "Te esperamos en el balneario.",
                        "¡Hola, " + r.clienteNombre() + "!",
                        "El personal confirmó tu reserva. Estos son los datos.",
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado", r.estado()),
                                new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Total", "$" + r.montoTotal())
                        ),
                        null,
                        null,
                        "Si todavía no abonaste, el pago se registra en el balneario.",
                        "¡Hola, " + r.clienteNombre() + "!\n\n"
                                + "Tu reserva fue confirmada.\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Período: " + r.desde() + " al " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos() + "\n"
                                + "Total: $" + r.montoTotal() + "\n\n"
                                + "Si todavía no abonaste, el pago se registra en el balneario."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> solicitudRechazada(DatosReservaEmail r) {

        return ejecutarEmail(
                r.clienteEmail(),
                "de solicitud rechazada",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "No pudimos confirmar tu solicitud",
                        "Tu solicitud de reserva no fue aceptada.",
                        "Tu solicitud no fue aceptada",
                        "Los recursos quedaron liberados.",
                        "Hola, " + r.clienteNombre() + ".",
                        "Lamentablemente no pudimos confirmar tu solicitud de reserva. Podés intentar con otras fechas o recursos.",
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado", r.estado()),
                                new EmailHtml.Dato("Desde", String.valueOf(r.desde())),
                                new EmailHtml.Dato("Hasta", String.valueOf(r.hasta())),
                                new EmailHtml.Dato("Recursos", r.recursos())
                        ),
                        null,
                        null,
                        null,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + "No pudimos confirmar tu solicitud de reserva.\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Desde: " + r.desde() + "\n"
                                + "Hasta: " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos()
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> reservaVencida(DatosReservaEmail r) {

        // VENCIDA = se pagaba en el balneario y no se presentó el día de inicio; CANCELADA = no pagó en Mercado Pago
        boolean sinConfirmar = "VENCIDA".equals(r.estado());

        String titulo = sinConfirmar
                ? "Tu reserva venció"
                : "Tu reserva fue cancelada por falta de pago";
        String detalle = sinConfirmar
                ? "Tu reserva venció porque no te presentaste a pagarla el día de inicio, y los recursos fueron liberados. Si todavía querés reservar, podés hacer una nueva reserva."
                : "No recibimos el pago dentro de los 15 minutos, por eso la reserva fue cancelada y los recursos fueron liberados.";

        return ejecutarEmail(
                r.clienteEmail(),
                "de reserva vencida",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Actualización de tu reserva",
                        "Tu reserva ya no está vigente.",
                        titulo,
                        "Los recursos quedaron liberados.",
                        "Hola, " + r.clienteNombre() + ".",
                        detalle,
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado", r.estado()),
                                new EmailHtml.Dato("Desde", String.valueOf(r.desde())),
                                new EmailHtml.Dato("Hasta", String.valueOf(r.hasta())),
                                new EmailHtml.Dato("Recursos", r.recursos())
                        ),
                        null,
                        null,
                        null,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + detalle + "\n\n"
                                + "Código: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Período: " + r.desde() + " al " + r.hasta()
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> cobroRegistrado(DatosReservaEmail r, DatosCobroEmail c) {

        List<EmailHtml.Dato> datos = new ArrayList<>();
        datos.add(new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())));
        datos.add(new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()));
        datos.add(new EmailHtml.Dato("Recursos", r.recursos()));
        datos.add(new EmailHtml.Dato("Subtotal", "$" + c.subtotal()));
        if (c.descuentoPorcentaje() > 0) {
            datos.add(new EmailHtml.Dato("Descuento por pago en efectivo", c.descuentoPorcentaje() + " %"));
        }
        datos.add(new EmailHtml.Dato("Total abonado", "$" + c.montoCobrado()));
        datos.add(new EmailHtml.Dato("Medio de pago", c.medioPago()));
        datos.add(new EmailHtml.Dato("Fecha de pago", String.valueOf(c.fecha())));
        datos.add(new EmailHtml.Dato("Número de ticket", String.valueOf(c.ticket())));

        String titulo = c.confirmoReserva()
                ? "Tu reserva está confirmada y abonada"
                : "Registramos tu pago";
        String detalle = c.confirmoReserva()
                ? "Recibimos tu pago en el balneario y tu reserva quedó confirmada. Este es tu comprobante."
                : "Recibimos tu pago en el balneario. Este es tu comprobante.";

        return ejecutarEmail(
                r.clienteEmail(),
                "de cobro de reserva",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Pago registrado en el balneario",
                        "Recibimos tu pago correctamente.",
                        titulo,
                        "Guardá este mail como comprobante.",
                        "¡Hola, " + r.clienteNombre() + "!",
                        detalle,
                        datos,
                        null,
                        null,
                        null,
                        "¡Hola, " + r.clienteNombre() + "!\n\n"
                                + detalle + "\n\n"
                                + "Reserva: " + r.codigo() + "\n"
                                + "Período: " + r.desde() + " al " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos() + "\n"
                                + "Total abonado: $" + c.montoCobrado() + "\n"
                                + "Fecha de pago: " + c.fecha() + "\n"
                                + "Ticket: " + c.ticket()
                )
        );
    }

    /**
     * @param medioDevolucion null si no hay devolución (se corrigió un cobro); si no, cómo se devuelve
     *                        ("por Mercado Pago" o "en el balneario"). C.6d.
     */
    @Async("emailExecutor")
    public CompletableFuture<Void> cobroAnulado(DatosReservaEmail r, double montoAnulado, String medioDevolucion) {
        boolean conDevolucion = medioDevolucion != null;
        String introduccion = conDevolucion
                ? "El personal del balneario anuló el cobro de tu reserva. Te vamos a devolver $" + montoAnulado + " "
                        + medioDevolucion + " y te avisamos por mail cuando esté hecho."
                : "El personal del balneario anuló el cobro registrado para tu reserva. Si ya habías abonado, consultá en administración.";
        String advertencia = conDevolucion
                ? "La reserva figura ahora sin cobrar. Podés seguir la devolución en \"Mis reservas\"."
                : "La reserva figura ahora sin cobrar: el pago se vuelve a registrar en el balneario.";

        return ejecutarEmail(
                r.clienteEmail(),
                "de cobro anulado",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Se anuló el cobro de tu reserva",
                        "El personal anuló un cobro registrado.",
                        "Anulamos el cobro de tu reserva",
                        "Tu reserva sigue vigente.",
                        "Hola, " + r.clienteNombre() + ".",
                        introduccion,
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado de la reserva", r.estado()),
                                new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Monto anulado", "$" + montoAnulado)
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + "Reserva: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Monto anulado: $" + montoAnulado + "\n\n"
                                + advertencia
                )
        );
    }

    /** Se aprobó la solicitud del cliente (ADR 0017): la reserva queda cancelada y lo pagado, para devolver. */
    @Async("emailExecutor")
    public CompletableFuture<Void> cancelacionConDevolucion(DatosReservaEmail r, double monto, String medioDevolucion) {
        String introduccion = "Aceptamos la cancelación de tu reserva. Te vamos a devolver $" + monto + " "
                + medioDevolucion + " y te avisamos por mail cuando esté hecho.";
        String advertencia = "Podés seguir la devolución en \"Mis reservas\".";

        return ejecutarEmail(
                r.clienteEmail(),
                "de cancelación con devolución",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Cancelamos tu reserva",
                        "Aceptamos tu solicitud de cancelación.",
                        "Tu reserva fue cancelada",
                        "Vamos a devolverte el dinero.",
                        "Hola, " + r.clienteNombre() + ".",
                        introduccion,
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Monto a devolver", "$" + monto)
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + "Reserva: " + r.codigo() + "\n"
                                + "Período: " + r.desde() + " al " + r.hasta() + "\n"
                                + "Recursos: " + r.recursos() + "\n\n"
                                + advertencia
                )
        );
    }

    /** El motivo lo escribió el personal para el cliente. La reserva no cambió. */
    @Async("emailExecutor")
    public CompletableFuture<Void> solicitudCancelacionRechazada(DatosReservaEmail r, String motivo) {
        String introduccion = "Revisamos tu pedido para cancelar la reserva y no pudimos aceptarlo.";
        String advertencia = "Si tenés dudas, consultá en administración.";

        return ejecutarEmail(
                r.clienteEmail(),
                "de cancelación no aceptada",
                () -> enviarPlantilla(
                        r.clienteEmail(),
                        "Tu solicitud de cancelación no fue aceptada",
                        "Revisamos tu pedido para cancelar la reserva.",
                        "Solicitud no aceptada",
                        "Tu reserva no tuvo cambios.",
                        "Hola, " + r.clienteNombre() + ".",
                        introduccion,
                        List.of(
                                new EmailHtml.Dato("Código de reserva", String.valueOf(r.codigo())),
                                new EmailHtml.Dato("Estado de la reserva", r.estado()),
                                new EmailHtml.Dato("Período", r.desde() + " al " + r.hasta()),
                                new EmailHtml.Dato("Recursos", r.recursos()),
                                new EmailHtml.Dato("Motivo", motivo)
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + r.clienteNombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + "Reserva: " + r.codigo() + "\n"
                                + "Estado: " + r.estado() + "\n"
                                + "Motivo: " + motivo + "\n\n"
                                + advertencia
                )
        );
    }

    // =========================================================
    // PEDIDOS
    // =========================================================

    @Async("emailExecutor")
    public CompletableFuture<Void> enviarLinkPagoPedido(DatosPedidoEmail p, String linkPago) {

        List<EmailHtml.Dato> datos = datosPedido(p);

        datos.add(new EmailHtml.Dato("Total a pagar", "$" + p.total()));

        return ejecutarEmail(
                p.clienteEmail(),
                "de enlace de pago de pedido",
                () -> enviarPlantilla(
                        p.clienteEmail(),
                        "Tu pedido está listo para pagar",
                        "Recibimos tu pedido correctamente.",
                        "Tu pedido está pendiente de pago",
                        "Completá el pago para que podamos prepararlo.",
                        "¡Hola, " + p.clienteNombre() + "!",
                        "Recibimos tu pedido. Te dejamos el detalle y el enlace para realizar el pago.",
                        datos,
                        "PAGAR CON MERCADO PAGO",
                        linkPago,
                        "Tenés 10 minutos para completar el pago. Si no se acredita dentro de ese plazo, el pedido será cancelado automáticamente.",
                        "¡Hola, " + p.clienteNombre() + "!\n\n"
                                + "Recibimos tu pedido.\n\n"
                                + "Código: " + p.codigo() + "\n"
                                + "Fecha: " + p.fecha() + "\n"
                                + "Tipo: " + p.tipo() + "\n\n"
                                + "Productos:\n" + p.productos() + "\n\n"
                                + "Total: $" + p.total() + "\n\n"
                                + "Enlace de pago: " + linkPago + "\n\n"
                                + "Tenés 10 minutos para completar el pago."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> confirmacionPagoPedido(DatosPedidoEmail p, DatosTicketEmail t) {

        List<EmailHtml.Dato> datos = datosPedido(p);

        datos.add(new EmailHtml.Dato("Total abonado", "$" + t.total()));
        datos.add(new EmailHtml.Dato("Número de ticket", String.valueOf(t.publicId())));
        datos.add(new EmailHtml.Dato("Fecha de pago", String.valueOf(t.fecha())));

        return ejecutarEmail(
                p.clienteEmail(),
                "de confirmación de pago de pedido",
                () -> enviarPlantilla(
                        p.clienteEmail(),
                        "Pago confirmado: tu pedido está en preparación",
                        "Recibimos tu pago correctamente.",
                        "¡Tu pedido está confirmado!",
                        "El pago fue registrado y tu pedido ya puede prepararse.",
                        "¡Hola, " + p.clienteNombre() + "!",
                        "Confirmamos que recibimos tu pago. Te compartimos el detalle del pedido y los datos del comprobante.",
                        datos,
                        null,
                        null,
                        "En breve un repartidor te llevará tu pedido. ¡Gracias por elegir ARENA!",
                        "¡Hola, " + p.clienteNombre() + "!\n\n"
                                + "Confirmamos que recibimos tu pago.\n\n"
                                + "Código: " + p.codigo() + "\n"
                                + "Fecha: " + p.fecha() + "\n"
                                + "Tipo: " + p.tipo() + "\n"
                                + "Productos:\n" + p.productos() + "\n\n"
                                + "Total abonado: $" + t.total() + "\n"
                                + "Ticket: " + t.publicId() + "\n"
                                + "Fecha de pago: " + t.fecha() + "\n\n"
                                + "En breve un repartidor te llevará tu pedido."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> pedidoCancelado(DatosPedidoEmail p) {

        return ejecutarEmail(
                p.clienteEmail(),
                "de pedido cancelado",
                () -> enviarPlantilla(
                        p.clienteEmail(),
                        "Tu pedido fue cancelado",
                        "Actualización sobre tu pedido.",
                        "Tu pedido fue cancelado",
                        "El enlace de pago dejó de estar disponible.",
                        "Hola, " + p.clienteNombre() + ".",
                        "Te avisamos que el pedido indicado a continuación fue cancelado. Si todavía lo querés, podés hacer uno nuevo.",
                        datosPedido(p),
                        null,
                        null,
                        null,
                        "Hola, " + p.clienteNombre() + ".\n\n"
                                + "Tu pedido fue cancelado.\n\n"
                                + "Código: " + p.codigo() + "\n"
                                + "Productos:\n" + p.productos() + "\n\n"
                                + "Si todavía lo querés, podés hacer uno nuevo."
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> pedidoCanceladoConPagoAnulado(DatosPedidoEmail p) {

        return ejecutarEmail(
                p.clienteEmail(),
                "de pedido cancelado con pago anulado",
                () -> enviarPlantilla(
                        p.clienteEmail(),
                        "Cancelamos tu pedido y anulamos el pago",
                        "Actualización sobre tu pedido.",
                        "Tu pedido fue cancelado",
                        "El pago quedó anulado en nuestro sistema.",
                        "Hola, " + p.clienteNombre() + ".",
                        "Cancelamos tu pedido y anulamos el pago registrado. Si ya habías abonado, acercate a la caja para coordinar la devolución.",
                        datosPedido(p),
                        null,
                        null,
                        null,
                        "Hola, " + p.clienteNombre() + ".\n\n"
                                + "Cancelamos tu pedido y anulamos el pago.\n\n"
                                + "Código: " + p.codigo() + "\n"
                                + "Productos:\n" + p.productos() + "\n\n"
                                + "Si ya habías abonado, acercate a la caja para coordinar la devolución."
                )
        );
    }

    // =========================================================
    // BAJA Y REACTIVACIÓN DE CUENTA DE CLIENTE
    // =========================================================

    /** propia: la pidió el cliente desde su perfil; si no, la hizo el personal. El motivo no se incluye. */
    @Async("emailExecutor")
    public CompletableFuture<Void> cuentaDadaDeBaja(DatosCuentaClienteEmail d, boolean propia) {
        String introduccion = propia
                ? "Confirmamos la baja de tu cuenta, tal como la pediste. Ya no vas a poder ingresar con ella."
                : "Te informamos que tu cuenta fue dada de baja por el balneario. Ya no vas a poder ingresar con ella.";
        String advertencia = propia
                ? "Si no pediste esta baja, comunicate con el balneario."
                : "Si creés que es un error, comunicate con el balneario.";

        return ejecutarEmail(
                d.email(),
                "de baja de cuenta",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu cuenta de ARENA fue dada de baja",
                        "Actualización sobre tu cuenta.",
                        "Cuenta dada de baja",
                        "Tu cuenta ya no está activa.",
                        "Hola, " + d.nombre() + ".",
                        introduccion,
                        List.of(
                                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                                new EmailHtml.Dato("Cuenta", d.email())
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + introduccion + "\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n"
                                + "Cuenta: " + d.email() + "\n\n"
                                + advertencia
                )
        );
    }

    @Async("emailExecutor")
    public CompletableFuture<Void> cuentaReactivada(DatosCuentaClienteEmail d) {
        String link = frontendUrl.replaceAll("/+$", "");
        String advertencia = "Si no recordás tu contraseña, podés restablecerla desde la pantalla de ingreso.";

        return ejecutarEmail(
                d.email(),
                "de reactivación de cuenta",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu cuenta de ARENA está activa de nuevo",
                        "Ya podés volver a ingresar.",
                        "Cuenta reactivada",
                        "Te damos la bienvenida de nuevo.",
                        "Hola, " + d.nombre() + ".",
                        "Tu cuenta fue reactivada. Ya podés ingresar con tu usuario de siempre.",
                        List.of(
                                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                                new EmailHtml.Dato("Cuenta", d.email())
                        ),
                        "INGRESAR",
                        link,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + "Tu cuenta fue reactivada. Ya podés ingresar con tu usuario de siempre.\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n"
                                + "Cuenta: " + d.email() + "\n\n"
                                + "Para ingresar: " + link + "\n\n"
                                + advertencia
                )
        );
    }

    /** Solicitud de reactivación rechazada (G.2). El motivo lo escribió el personal para el cliente. */
    @Async("emailExecutor")
    public CompletableFuture<Void> solicitudReactivacionRechazada(DatosSolicitudEmail d) {
        String advertencia = "Si tenés dudas, comunicate con el balneario.";

        return ejecutarEmail(
                d.email(),
                "de solicitud de reactivación rechazada",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu solicitud de reactivación no fue aceptada",
                        "Revisamos tu pedido para reactivar la cuenta.",
                        "Solicitud no aceptada",
                        "Tu cuenta sigue dada de baja.",
                        "Hola, " + d.nombre() + ".",
                        "Revisamos tu pedido para reactivar la cuenta y no pudimos aceptarlo.",
                        List.of(
                                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                                new EmailHtml.Dato("Motivo", d.motivo())
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + "Revisamos tu pedido para reactivar la cuenta y no pudimos aceptarlo.\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n"
                                + "Motivo: " + d.motivo() + "\n\n"
                                + advertencia
                )
        );
    }

    /** Cambio de DNI aprobado (G.3). No incluye el número: el cliente lo ve en su perfil. */
    @Async("emailExecutor")
    public CompletableFuture<Void> cambioDniAprobado(DatosSolicitudEmail d) {
        String advertencia = "Si no pediste este cambio, comunicate con el balneario.";

        return ejecutarEmail(
                d.email(),
                "de cambio de DNI aprobado",
                () -> enviarPlantilla(
                        d.email(),
                        "Actualizamos tu DNI",
                        "Revisamos tu pedido para cambiar el DNI.",
                        "Cambio de DNI aprobado",
                        "Tu cuenta ya tiene el DNI nuevo.",
                        "Hola, " + d.nombre() + ".",
                        "Revisamos tu pedido y actualizamos el DNI de tu cuenta. Podés verlo en tu perfil. "
                                + "Las fotos que enviaste ya fueron eliminadas.",
                        List.of(new EmailHtml.Dato("Usuario", d.nombreUsuario())),
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + "Revisamos tu pedido y actualizamos el DNI de tu cuenta. Podés verlo en tu perfil. "
                                + "Las fotos que enviaste ya fueron eliminadas.\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n\n"
                                + advertencia
                )
        );
    }

    /** Solicitud de cambio de DNI rechazada (G.3). El motivo lo escribió el personal para el cliente. */
    @Async("emailExecutor")
    public CompletableFuture<Void> solicitudCambioDniRechazada(DatosSolicitudEmail d) {
        String advertencia = "Podés enviar una nueva solicitud desde tu perfil. Si tenés dudas, comunicate con el balneario.";

        return ejecutarEmail(
                d.email(),
                "de cambio de DNI rechazado",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu solicitud de cambio de DNI no fue aceptada",
                        "Revisamos tu pedido para cambiar el DNI.",
                        "Solicitud no aceptada",
                        "Tu DNI sigue sin cambios.",
                        "Hola, " + d.nombre() + ".",
                        "Revisamos tu pedido para cambiar el DNI y no pudimos aceptarlo. "
                                + "Las fotos que enviaste ya fueron eliminadas.",
                        List.of(
                                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                                new EmailHtml.Dato("Motivo", d.motivo())
                        ),
                        null,
                        null,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + "Revisamos tu pedido para cambiar el DNI y no pudimos aceptarlo. "
                                + "Las fotos que enviaste ya fueron eliminadas.\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n"
                                + "Motivo: " + d.motivo() + "\n\n"
                                + advertencia
                )
        );
    }

    // =========================================================
    // OLVIDÉ MI USUARIO
    // =========================================================

    @Async("emailExecutor")
    public CompletableFuture<Void> enviarUsuarioOlvidado(DatosUsuarioOlvidadoEmail d) {
        String link = frontendUrl.replaceAll("/+$", "");
        String advertencia = "Si no pediste este recordatorio, podés ignorar este correo: "
                + "nadie puede entrar a tu cuenta solo con el nombre de usuario. "
                + "Si tampoco recordás la contraseña, podés restablecerla desde la pantalla de ingreso.";

        return ejecutarEmail(
                d.email(),
                "de usuario olvidado",
                () -> enviarPlantilla(
                        d.email(),
                        "Tu nombre de usuario de ARENA",
                        "Te recordamos con qué usuario ingresás.",
                        "Recordatorio de usuario",
                        "Estos son los datos para ingresar a tu cuenta.",
                        "Hola, " + d.nombre() + ".",
                        "Recibimos un pedido para recordar el nombre de usuario asociado a este correo.",
                        List.of(
                                new EmailHtml.Dato("Usuario", d.nombreUsuario()),
                                new EmailHtml.Dato("Cuenta", d.email())
                        ),
                        "INGRESAR",
                        link,
                        advertencia,
                        "Hola, " + d.nombre() + ".\n\n"
                                + "Recibimos un pedido para recordar el nombre de usuario asociado a este correo.\n\n"
                                + "Usuario: " + d.nombreUsuario() + "\n"
                                + "Cuenta: " + d.email() + "\n\n"
                                + "Para ingresar: " + link + "\n\n"
                                + advertencia
                )
        );
    }

    // =========================================================
    // RECUPERACIÓN DE CONTRASEÑA
    // =========================================================

    @Async("emailExecutor")
    public CompletableFuture<Void> enviarResetContrasenia(
            String email,
            String nombreUsuario,
            String token
    ) {
        String baseUrl = frontendUrl.replaceAll("/+$", "");

        String link = baseUrl
                + RUTA_RESTABLECER_CONTRASENIA + "?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);

        return ejecutarEmail(
                email,
                "de recuperación de contraseña",
                () -> enviarPlantilla(
                        email,
                        "Restablecé tu contraseña de ARENA",
                        "Recibimos una solicitud para cambiar tu contraseña.",
                        "Recuperación de contraseña",
                        "Volvé a acceder a tu cuenta de forma segura.",
                        "Hola, " + nombreUsuario + ".",
                        "Recibimos una solicitud para restablecer la contraseña de tu cuenta.",
                        List.of(
                                new EmailHtml.Dato(
                                        "Cuenta",
                                        email
                                ),
                                new EmailHtml.Dato(
                                        "Validez del enlace",
                                        "30 minutos"
                                )
                        ),
                        "RESTABLECER CONTRASEÑA",
                        link,
                        "Si no solicitaste este cambio, podés ignorar este correo. Tu contraseña actual seguirá siendo válida.",
                        "Hola, " + nombreUsuario + ".\n\n"
                                + "Recibimos una solicitud para restablecer tu contraseña.\n\n"
                                + "Ingresá en el siguiente enlace para crear una nueva contraseña:\n"
                                + link + "\n\n"
                                + "El enlace es válido durante 30 minutos.\n"
                                + "Si no solicitaste este cambio, ignorá este mensaje."
                )
        );
    }

    // =========================================================
    // AVISOS AL PERSONAL
    // =========================================================

    /**
     * Aviso a los gerentes: entró un pago online con la reserva o el pedido ya cerrado (cancelado, vencido o
     * rechazado). No se aplicó: hay que devolverlo a mano desde Mercado Pago. Es el único mail que va al
     * personal y no al cliente. Se manda uno por destinatario: si falla uno, los demás salen igual.
     */
    @Async("emailExecutor")
    public CompletableFuture<Void> pagoTardioADevolver(DatosPagoADevolverEmail d, List<String> destinatarios) {
        String operacion = d.operacion().toLowerCase();
        String conArticulo = ("reserva".equals(operacion) ? "la " : "el ") + operacion;
        String importe = "$" + d.monto() + " " + d.moneda();
        String cliente = d.clienteNombre() + " (" + d.clienteEmail() + ")";
        String fecha = d.fechaRegistro() == null ? "" : d.fechaRegistro().withNano(0).toString().replace('T', ' ');

        List<CompletableFuture<Void>> envios = destinatarios.stream()
                .map(destinatario -> ejecutarEmail(
                        destinatario,
                        "de pago tardío a devolver",
                        () -> enviarPlantilla(
                                destinatario,
                                "Pago online a devolver: " + operacion + " " + d.estado().toLowerCase(),
                                "Entró un pago de Mercado Pago que no se aplicó.",
                                "Pago online a devolver",
                                Character.toUpperCase(conArticulo.charAt(0)) + conArticulo.substring(1) + " ya no estaba pendiente cuando llegó el pago.",
                                "Hola.",
                                "Mercado Pago aprobó un pago de " + conArticulo + " que llegó cuando ya estaba "
                                        + d.estado().toLowerCase() + ". No se reactivó nada: el pago quedó registrado "
                                        + "para devolver y hay que devolverlo desde Mercado Pago.",
                                List.of(
                                        new EmailHtml.Dato(d.operacion(), String.valueOf(d.codigo())),
                                        new EmailHtml.Dato("Estado", d.estado()),
                                        new EmailHtml.Dato("Cliente", cliente),
                                        new EmailHtml.Dato("Importe", importe),
                                        new EmailHtml.Dato("Pago de Mercado Pago", d.paymentIdMp()),
                                        new EmailHtml.Dato("Registrado", fecha)
                                ),
                                null,
                                null,
                                "Buscá el pago en Mercado Pago con el número indicado y devolvelo desde ahí.",
                                "Hola.\n\n"
                                        + "Entró un pago online que no se aplicó: " + conArticulo + " ya estaba "
                                        + d.estado().toLowerCase() + ". Hay que devolverlo desde Mercado Pago.\n\n"
                                        + d.operacion() + ": " + d.codigo() + "\n"
                                        + "Estado: " + d.estado() + "\n"
                                        + "Cliente: " + cliente + "\n"
                                        + "Importe: " + importe + "\n"
                                        + "Pago de Mercado Pago: " + d.paymentIdMp() + "\n"
                                        + "Registrado: " + fecha
                        )))
                .toList();
        return CompletableFuture.allOf(envios.toArray(CompletableFuture[]::new));
    }

    // =========================================================
    // DEVOLUCIÓN REGISTRADA (C.6c): aviso al cliente
    // =========================================================

    /**
     * La devolución se hizo a mano (panel de Mercado Pago o caja) y el personal la registró.
     * No incluye el motivo interno ni quién la registró.
     */
    @Async("emailExecutor")
    public CompletableFuture<Void> devolucionRegistrada(DatosDevolucionEmail d) {
        String operacion = d.operacion().toLowerCase();
        String deTu = "de tu " + operacion;
        String devuelto = "$" + d.montoDevuelto();
        String fecha = d.fecha() == null ? "" : d.fecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String resumen = d.parcial()
                ? "Te devolvimos " + devuelto + " de un pago de $" + d.montoPago() + " " + deTu + "."
                : "Te devolvimos " + devuelto + " " + deTu + ".";
        String aclaracion = d.online()
                ? "Según tu medio de pago, la devolución puede tardar unos días en verse en tu cuenta de Mercado Pago o en el resumen de tu tarjeta."
                : "Si tenés dudas sobre la devolución, acercate a la caja del balneario.";

        List<EmailHtml.Dato> datos = new ArrayList<>(List.of(
                new EmailHtml.Dato(d.operacion(), String.valueOf(d.codigo())),
                new EmailHtml.Dato("Monto devuelto", devuelto)));
        if (d.parcial()) datos.add(new EmailHtml.Dato("Pago original", "$" + d.montoPago()));
        datos.add(new EmailHtml.Dato("Fecha", fecha));
        datos.add(new EmailHtml.Dato("Medio", d.medio()));

        return ejecutarEmail(
                d.clienteEmail(),
                "de devolución registrada",
                () -> enviarPlantilla(
                        d.clienteEmail(),
                        "Te devolvimos el pago " + deTu,
                        resumen,
                        "Registramos tu devolución",
                        resumen,
                        "Hola, " + d.clienteNombre() + ".",
                        resumen + " La devolución se hizo por " + d.medio() + ".",
                        datos,
                        null,
                        null,
                        aclaracion,
                        "Hola, " + d.clienteNombre() + ".\n\n"
                                + resumen + "\n\n"
                                + d.operacion() + ": " + d.codigo() + "\n"
                                + "Monto devuelto: " + devuelto + "\n"
                                + (d.parcial() ? "Pago original: $" + d.montoPago() + "\n" : "")
                                + "Fecha: " + fecha + "\n"
                                + "Medio: " + d.medio() + "\n\n"
                                + aclaracion
                )
        );
    }
}
