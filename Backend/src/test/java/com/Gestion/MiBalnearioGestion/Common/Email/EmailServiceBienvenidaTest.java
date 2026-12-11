package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosBienvenidaClienteEmail;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Bienvenida de un cliente que se registró solo, sin SMTP real. */
@ExtendWith(OutputCaptureExtension.class)
class EmailServiceBienvenidaTest {

    @Test
    void laBienvenidaVaAlClienteYElLogLaNombraBien(CapturedOutput salida) throws Exception {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
        EmailService emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "mailFrom", "no-reply@arena.test");

        assertFalse(emailService.BienvenidaClienteRegistro(new DatosBienvenidaClienteEmail("ana@example.com", "Ana"))
                .isCompletedExceptionally());

        ArgumentCaptor<MimeMessage> enviado = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(enviado.capture());
        MimeMessage mensaje = enviado.getValue();
        assertEquals("ana@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Te damos la bienvenida a ARENA", mensaje.getSubject());
        mensaje.saveChanges();
        StringBuilder texto = new StringBuilder();
        juntar(mensaje.getContent(), texto);
        assertTrue(texto.toString().contains("¡Hola, Ana!"));
        assertTrue(salida.getAll().contains("Email de bienvenida a cliente registrado enviado"));
        assertFalse(salida.getAll().contains("confirmación de pago"));
    }

    private static void juntar(Object parte, StringBuilder texto) throws Exception {
        if (parte instanceof Multipart multi) {
            for (int i = 0; i < multi.getCount(); i++) juntar(multi.getBodyPart(i).getContent(), texto);
        } else if (parte instanceof String cadena) {
            texto.append(cadena);
        }
    }
}
