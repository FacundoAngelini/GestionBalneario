package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosSolicitudEmail;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Mails de solicitudes: reactivación rechazada (G.2) y cambio de DNI aprobado o rechazado (G.3), sin SMTP real. */
class EmailServiceSolicitudTest {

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
    void rechazoLlegaAlClienteConElMotivo() throws Exception {
        DatosSolicitudEmail datos = new DatosSolicitudEmail("mgomez@example.com", "María", "mgomez.2026", "Deuda <pendiente>");

        assertFalse(emailService.solicitudReactivacionRechazada(datos).isCompletedExceptionally());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        assertEquals("mgomez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu solicitud de reactivación no fue aceptada", mensaje.getSubject());
        String contenido = texto(mensaje);
        assertTrue(contenido.contains("mgomez.2026"));
        assertTrue(contenido.contains("Motivo: Deuda <pendiente>"), "texto plano con el motivo");
        assertTrue(contenido.contains("Deuda &lt;pendiente&gt;"), "en el HTML el motivo va escapado");
    }

    @Test
    void cambioDeDniAprobadoNoIncluyeElNumero() throws Exception {
        DatosSolicitudEmail datos = new DatosSolicitudEmail("mgomez@example.com", "María", "mgomez.2026", null);

        assertFalse(emailService.cambioDniAprobado(datos).isCompletedExceptionally());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        assertEquals("mgomez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Actualizamos tu DNI", mensaje.getSubject());
        String contenido = texto(mensaje);
        assertTrue(contenido.contains("mgomez.2026"));
        assertTrue(contenido.contains("fotos que enviaste ya fueron eliminadas"));
        assertFalse(contenido.contains("Motivo"));
    }

    @Test
    void cambioDeDniRechazadoLlegaConElMotivo() throws Exception {
        DatosSolicitudEmail datos = new DatosSolicitudEmail("mgomez@example.com", "María", "mgomez.2026", "Foto <borrosa>");

        assertFalse(emailService.solicitudCambioDniRechazada(datos).isCompletedExceptionally());

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        assertEquals("Tu solicitud de cambio de DNI no fue aceptada", mensaje.getSubject());
        String contenido = texto(mensaje);
        assertTrue(contenido.contains("Motivo: Foto <borrosa>"), "texto plano con el motivo");
        assertTrue(contenido.contains("Foto &lt;borrosa&gt;"), "en el HTML el motivo va escapado");
    }

    private static String texto(Part parte) throws Exception {
        Object contenido = parte.getContent();
        if (contenido instanceof String s) return s;
        StringBuilder sb = new StringBuilder();
        Multipart multi = (Multipart) contenido;
        for (int i = 0; i < multi.getCount(); i++) sb.append(texto(multi.getBodyPart(i)));
        return sb.toString();
    }
}
