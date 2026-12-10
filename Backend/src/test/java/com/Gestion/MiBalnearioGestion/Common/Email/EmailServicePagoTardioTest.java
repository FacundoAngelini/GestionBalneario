package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosPagoADevolverEmail;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Aviso a los gerentes de un pago online que llegó tarde y hay que devolver (C.5), sin SMTP real. */
class EmailServicePagoTardioTest {

    private static final UUID CODIGO = UUID.fromString("3f2b8c1e-0000-4000-8000-000000000001");
    private static final LocalDateTime REGISTRO = LocalDateTime.of(2026, 12, 8, 15, 30, 45, 123_000_000);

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
    void avisoDeReservaLlevaLosDatosParaDevolverElPago() throws Exception {
        assertFalse(emailService.pagoTardioADevolver(datos("Reserva", "CANCELADA"), List.of("gerente@example.com"))
                .isCompletedExceptionally());

        MimeMessage mensaje = enviados(1).get(0);
        assertEquals("gerente@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Pago online a devolver: reserva cancelada", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains(CODIGO.toString()));
        assertTrue(contenido.contains("CANCELADA"));
        assertTrue(contenido.contains("Ana Pérez"));
        assertTrue(contenido.contains("ana@example.com"));
        assertTrue(contenido.contains("$15000.00 ARS"));
        assertTrue(contenido.contains("987654321"), "el id del pago de Mercado Pago, para buscarlo y devolverlo");
        assertTrue(contenido.contains("2026-12-08 15:30:45"), "fecha legible, sin la T ni los nanosegundos");
        assertTrue(contenido.contains("la reserva ya estaba cancelada"));
        assertTrue(contenido.contains("devolverlo desde Mercado Pago"));
    }

    @Test
    void avisoDePedidoUsaElArticuloMasculino() throws Exception {
        emailService.pagoTardioADevolver(datos("Pedido", "CANCELADO"), List.of("gerente@example.com"));

        MimeMessage mensaje = enviados(1).get(0);
        assertEquals("Pago online a devolver: pedido cancelado", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("el pedido ya estaba cancelado"));
        assertTrue(contenido.contains("El pedido ya no estaba pendiente"));
        assertFalse(contenido.contains("la pedido"));
    }

    @Test
    void seMandaUnMailPorCadaGerente() throws Exception {
        emailService.pagoTardioADevolver(datos("Reserva", "VENCIDA"), List.of("uno@example.com", "dos@example.com"));

        List<MimeMessage> mensajes = enviados(2);
        assertEquals("uno@example.com", mensajes.get(0).getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("dos@example.com", mensajes.get(1).getRecipients(Message.RecipientType.TO)[0].toString());
        // Cada mail va a un solo gerente: no se exponen las direcciones de los demás
        assertEquals(1, mensajes.get(0).getAllRecipients().length);
    }

    @Test
    void siFallaUnEnvioLosDemasSalenIgualYElResultadoTerminaConError() {
        doThrow(new MailSendException("SMTP caído")).doNothing().when(mailSender).send(any(MimeMessage.class));

        boolean conError = emailService.pagoTardioADevolver(datos("Reserva", "RECHAZADA"),
                List.of("uno@example.com", "dos@example.com")).isCompletedExceptionally();

        assertTrue(conError);
        verify(mailSender, times(2)).send(any(MimeMessage.class));
    }

    @Test
    void elNombreDelClienteSeEscapaEnElHtml() throws Exception {
        DatosPagoADevolverEmail conHtml = new DatosPagoADevolverEmail("Reserva", CODIGO, "CANCELADA",
                "<b>Ana</b>", "ana@example.com", new BigDecimal("15000.00"), "ARS", "987654321", REGISTRO);

        emailService.pagoTardioADevolver(conHtml, List.of("gerente@example.com"));

        String contenido = contenido(enviados(1).get(0));
        // En la parte HTML el nombre va escapado (no se interpreta como etiqueta); la de texto plano lo deja tal cual
        assertTrue(contenido.contains("&lt;b&gt;Ana&lt;/b&gt;"));
    }

    private static DatosPagoADevolverEmail datos(String operacion, String estado) {
        return new DatosPagoADevolverEmail(operacion, CODIGO, estado, "Ana Pérez", "ana@example.com",
                new BigDecimal("15000.00"), "ARS", "987654321", REGISTRO);
    }

    private List<MimeMessage> enviados(int cantidad) {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender, times(cantidad)).send(captor.capture());
        return captor.getAllValues();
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
