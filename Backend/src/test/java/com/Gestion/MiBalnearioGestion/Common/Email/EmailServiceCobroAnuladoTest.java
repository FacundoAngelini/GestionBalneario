package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosReservaEmail;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Mails de cobro de reserva anulado (C.6d) y de la solicitud de cancelación (ADR 0017), sin SMTP real. */
class EmailServiceCobroAnuladoTest {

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
    void conDevolucionAvisaCuantoYPorDonde() throws Exception {
        emailService.cobroAnulado(datos(), 18000.0, "por Mercado Pago");

        String contenido = contenido(enviado());
        assertTrue(contenido.contains("Te vamos a devolver $18000.0 por Mercado Pago"));
        assertTrue(contenido.contains("te avisamos por mail cuando esté hecho"));
        assertTrue(contenido.contains("Mis reservas"));
        assertFalse(contenido.contains("Si ya habías abonado"));
    }

    @Test
    void sinDevolucionMantieneElTextoDeSiempre() throws Exception {
        emailService.cobroAnulado(datos(), 18000.0, null);

        String contenido = contenido(enviado());
        assertTrue(contenido.contains("Si ya habías abonado, consultá en administración."));
        assertFalse(contenido.contains("Te vamos a devolver"));
    }

    @Test
    void laCancelacionAprobadaDiceCuantoSeDevuelveYPorDonde() throws Exception {
        emailService.cancelacionConDevolucion(datos(), 18000.0, "por Mercado Pago");

        String contenido = contenido(enviado());
        assertTrue(contenido.contains("Aceptamos la cancelación de tu reserva. Te vamos a devolver $18000.0 por Mercado Pago"));
        assertTrue(contenido.contains("Carpa 12"));
        assertFalse(contenido.contains("sigue vigente"));
    }

    @Test
    void laCancelacionRechazadaLlevaElMotivoYElEstadoDeLaReserva() throws Exception {
        emailService.solicitudCancelacionRechazada(datos(), "Temporada alta");

        String contenido = contenido(enviado());
        assertTrue(contenido.contains("Motivo: Temporada alta"));
        assertTrue(contenido.contains("Estado: CONFIRMADA"));
        assertFalse(contenido.contains("devolver"));
    }

    private static DatosReservaEmail datos() {
        return new DatosReservaEmail("Ana", "ana@example.com", UUID.randomUUID(), "CONFIRMADA", 20000.0,
                LocalDate.of(2026, 12, 8), LocalDate.of(2026, 12, 9), "Carpa 12");
    }

    private MimeMessage enviado() {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }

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
