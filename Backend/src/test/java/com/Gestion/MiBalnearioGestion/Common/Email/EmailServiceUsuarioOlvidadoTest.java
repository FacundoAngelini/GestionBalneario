package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosUsuarioOlvidadoEmail;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** El mail "olvidé mi usuario" va al email de la cuenta y lleva el nombre de usuario (sin SMTP real). */
class EmailServiceUsuarioOlvidadoTest {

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
    void mandaElNombreDeUsuarioAlEmailDeLaCuenta() throws Exception {
        CompletableFuture<Void> resultado = emailService.enviarUsuarioOlvidado(
                new DatosUsuarioOlvidadoEmail("mgomez@example.com", "María", "mgomez.2026"));

        assertFalse(resultado.isCompletedExceptionally());
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();

        assertEquals("mgomez@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Tu nombre de usuario de ARENA", mensaje.getSubject());

        ByteArrayOutputStream crudo = new ByteArrayOutputStream();
        mensaje.writeTo(crudo);
        String contenido = crudo.toString(StandardCharsets.UTF_8);
        assertTrue(contenido.contains("mgomez.2026"), "el cuerpo debe incluir el nombre de usuario");
        assertTrue(contenido.contains("http://localhost:4200"), "el cuerpo debe incluir el link para ingresar");
    }
}
