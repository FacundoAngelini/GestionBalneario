package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosCuentaClienteEmail;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Mails de baja y reactivación de la cuenta de un cliente (sin SMTP real). */
class EmailServiceCuentaClienteTest {

    private static final DatosCuentaClienteEmail DATOS =
            new DatosCuentaClienteEmail("mgomez@example.com", "María", "mgomez.2026");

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
    void bajaPropiaConfirmaLaBajaPedida() throws Exception {
        assertFalse(emailService.cuentaDadaDeBaja(DATOS, true).isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("mgomez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu cuenta de ARENA fue dada de baja", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("mgomez.2026"));
        assertTrue(contenido.contains("tal como la pediste"));
        assertFalse(contenido.contains("por el balneario"));
    }

    @Test
    void bajaPorElPersonalLoIndicaYSugiereContactar() throws Exception {
        emailService.cuentaDadaDeBaja(DATOS, false);

        String contenido = contenido(enviado());
        assertTrue(contenido.contains("dada de baja por el balneario"));
        assertTrue(contenido.contains("Si creés que es un error"));
        assertFalse(contenido.contains("tal como la pediste"));
    }

    @Test
    void reactivacionLlevaElLinkParaIngresar() throws Exception {
        CompletableFuture<Void> resultado = emailService.cuentaReactivada(DATOS);

        assertFalse(resultado.isCompletedExceptionally());
        MimeMessage mensaje = enviado();
        assertEquals("mgomez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu cuenta de ARENA está activa de nuevo", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("mgomez.2026"));
        assertTrue(contenido.contains("http://localhost:4200"));
        assertFalse(contenido.contains("http://localhost:4200//"), "la barra final de la URL se quita");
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
