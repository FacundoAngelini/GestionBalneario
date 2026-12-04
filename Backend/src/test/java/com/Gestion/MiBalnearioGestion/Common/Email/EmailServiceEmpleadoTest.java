package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosEmpleadoEmail;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Mails de la cuenta de un empleado: alta, baja, reactivación y cambio de estado (sin SMTP real). */
class EmailServiceEmpleadoTest {

    private static final DatosEmpleadoEmail DATOS =
            new DatosEmpleadoEmail("jperez@example.com", "Juan", "jperez.caja", "CAJERO", "Playa Norte");

    private JavaMailSender mailSender;
    private EmailService emailService;

    @BeforeEach
    void preparar() {
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "mailFrom", "no-reply@arena.test");
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:4200/");
    }

    @Test
    void bienvenidaLlevaUsuarioFuncionSectorYLinkSinContrasenia() throws Exception {
        assertFalse(emailService.bienvenidaEmpleado(DATOS).isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("jperez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Bienvenido al equipo de ARENA", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("jperez.caja"));
        assertTrue(contenido.contains("CAJERO"));
        assertTrue(contenido.contains("Playa Norte"));
        assertTrue(contenido.contains("http://localhost:4200"));
        assertFalse(contenido.contains("http://localhost:4200//"), "la barra final de la URL se quita");
        assertFalse(contenido.toLowerCase().contains("contraseña:"), "la contraseña nunca viaja en el mail");
    }

    @Test
    void bajaAvisaQueNoPuedeIngresar() throws Exception {
        assertFalse(emailService.empleadoDadoDeBaja(DATOS).isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("jperez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu cuenta de empleado de ARENA fue dada de baja", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("jperez.caja"));
        assertTrue(contenido.contains("Ya no vas a poder ingresar"));
        assertTrue(contenido.contains("Si creés que es un error"));
    }

    @Test
    void reactivacionLlevaElLinkParaIngresar() throws Exception {
        assertFalse(emailService.empleadoReactivado(DATOS).isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("Tu cuenta de empleado de ARENA está activa de nuevo", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("jperez.caja"));
        assertTrue(contenido.contains("fue reactivada"));
        assertTrue(contenido.contains("http://localhost:4200"));
    }

    @ParameterizedTest
    @CsvSource({"SUSPENDIDO, Suspendido", "VACACIONES, Vacaciones", "LICENCIA, Licencia"})
    void estadoRestringidoAvisaQueSoloVePerfilYCuandoSeAplica(EEstadoEmpleado estado, String etiqueta) throws Exception {
        assertFalse(emailService.estadoEmpleadoCambiado(DATOS, estado).isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("jperez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu estado en ARENA cambió a " + etiqueta, mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("Tu estado cambió a " + etiqueta));
        assertTrue(contenido.contains("solo vas a poder ver tu perfil y tu historial"));
        assertTrue(contenido.contains(EmailService.AVISO_APLICACION_ESTADO));
    }

    @Test
    void vueltaAActivoAvisaQueRecuperaElAcceso() throws Exception {
        emailService.estadoEmpleadoCambiado(DATOS, EEstadoEmpleado.ACTIVO);

        MimeMessage mensaje = enviado();
        assertEquals("Tu estado en ARENA cambió a Activo", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("recuperás el acceso"));
        assertTrue(contenido.contains(EmailService.AVISO_APLICACION_ESTADO));
        assertFalse(contenido.contains("solo vas a poder ver tu perfil"));
    }

    @Test
    void siElEnvioFallaElResultadoTerminaConError() {
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(MimeMessage.class));

        assertTrue(emailService.empleadoDadoDeBaja(DATOS).isCompletedExceptionally());
        assertTrue(emailService.estadoEmpleadoCambiado(DATOS, EEstadoEmpleado.SUSPENDIDO).isCompletedExceptionally());
    }

    private MimeMessage enviado() {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

    /** Texto decodificado de todas las partes (plano y HTML), sin depender de la codificación MIME. */
    private static String contenido(MimeMessage mensaje) throws Exception {
        mensaje.saveChanges();
        StringBuilder texto = new StringBuilder();
        juntar(mensaje.getContent(), texto);
        return texto.toString();
    }

    private static void juntar(Object parte, StringBuilder texto) throws Exception {
        if (parte instanceof Multipart multi) {
            for (int i = 0; i < multi.getCount(); i++) juntar(multi.getBodyPart(i).getContent(), texto);
        } else if (parte instanceof String cadena) {
            texto.append(cadena).append(System.lineSeparator());
        }
    }
}
