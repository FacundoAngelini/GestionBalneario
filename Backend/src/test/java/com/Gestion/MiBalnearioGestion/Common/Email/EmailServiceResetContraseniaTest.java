package com.Gestion.MiBalnearioGestion.Common.Email;

import jakarta.mail.BodyPart;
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

/** El link del mail de recuperación apunta a la ruta del frontend /auth/restablecer-contrasenia (sin SMTP real). */
class EmailServiceResetContraseniaTest {

    private JavaMailSender mailSender;
    private EmailService emailService;

    @BeforeEach
    void preparar() {
        mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenAnswer(i -> new MimeMessage(Session.getInstance(new Properties())));
        emailService = new EmailService(mailSender);
        ReflectionTestUtils.setField(emailService, "mailFrom", "no-reply@arena.test");
        // Con barras al final a propósito: el link no debe quedar con "//auth"
        ReflectionTestUtils.setField(emailService, "frontendUrl", "http://localhost:4200//");
    }

    @Test
    void elLinkApuntaALaRutaDeRestablecerDelFrontend() throws Exception {
        String token = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d";

        String contenido = enviarYLeer("mgomez@example.com", "mgomez", token);

        assertTrue(contenido.contains("http://localhost:4200/auth/restablecer-contrasenia?token=" + token),
                "el cuerpo debe incluir el link a la pantalla de restablecer con el token");
        assertFalse(contenido.contains("/reset-password"), "no debe quedar la ruta vieja");
        assertFalse(contenido.contains("4200//auth"), "no debe haber barras dobles");
    }

    @Test
    void elTokenVaCodificadoEnElLink() throws Exception {
        String contenido = enviarYLeer("mgomez@example.com", "mgomez", "a b&c");

        assertTrue(contenido.contains("restablecer-contrasenia?token=a+b%26c"),
                "el token debe ir codificado para URL");
    }

    private String enviarYLeer(String email, String usuario, String token) throws Exception {
        CompletableFuture<Void> resultado = emailService.enviarResetContrasenia(email, usuario, token);

        assertFalse(resultado.isCompletedExceptionally());
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        assertEquals(email, mensaje.getRecipients(Message.RecipientType.TO)[0].toString());

        mensaje.saveChanges();
        return textoDecodificado(mensaje.getContent());
    }

    /** Junta el texto de todas las partes ya decodificadas (el cuerpo crudo va en quoted-printable). */
    private static String textoDecodificado(Object contenido) throws Exception {
        if (contenido instanceof Multipart partes) {
            StringBuilder texto = new StringBuilder();
            for (int i = 0; i < partes.getCount(); i++) {
                BodyPart parte = partes.getBodyPart(i);
                texto.append(textoDecodificado(parte.getContent())).append(System.lineSeparator());
            }
            return texto.toString();
        }
        return contenido instanceof String s ? s : "";
    }
}
