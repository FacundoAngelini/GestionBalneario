package com.Gestion.MiBalnearioGestion.Common.Email;

import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosDevolucionEmail;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Aviso al cliente de una devolución registrada (C.6c), sin SMTP real. */
class EmailServiceDevolucionTest {

    private static final UUID CODIGO = UUID.fromString("3f2b8c1e-0000-4000-8000-000000000002");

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
    void devolucionOnlineCompletaVaAlClienteConLosDatos() throws Exception {
        assertFalse(emailService.devolucionRegistrada(datos("Reserva", "15000.00", "15000.00", "Mercado Pago (online)", true))
                .isCompletedExceptionally());

        MimeMessage mensaje = enviado();
        assertEquals("ana@example.com", mensaje.getRecipients(Message.RecipientType.TO)[0].toString());
        assertEquals("Te devolvimos el pago de tu reserva", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("Hola, Ana."));
        assertTrue(contenido.contains("Te devolvimos $15000.00 de tu reserva."));
        assertTrue(contenido.contains(CODIGO.toString()));
        assertTrue(contenido.contains("08/12/2026"));
        assertTrue(contenido.contains("Mercado Pago (online)"));
        assertTrue(contenido.contains("puede tardar unos días"));
        assertFalse(contenido.contains("Pago original"), "una devolución completa no muestra el pago original");
    }

    @Test
    void devolucionParcialDeUnPedidoEnCajaLoAclara() throws Exception {
        emailService.devolucionRegistrada(datos("Pedido", "500", "2500.0", "Efectivo", false));

        MimeMessage mensaje = enviado();
        assertEquals("Te devolvimos el pago de tu pedido", mensaje.getSubject());
        String contenido = contenido(mensaje);
        assertTrue(contenido.contains("Te devolvimos $500 de un pago de $2500.0 de tu pedido."));
        assertTrue(contenido.contains("Pago original"));
        assertTrue(contenido.contains("acercate a la caja"));
        assertFalse(contenido.contains("puede tardar unos días"));
    }

    private static DatosDevolucionEmail datos(String operacion, String devuelto, String pago, String medio, boolean online) {
        return new DatosDevolucionEmail("Ana", "ana@example.com", operacion, CODIGO, new BigDecimal(devuelto),
                new BigDecimal(pago), LocalDate.of(2026, 12, 8), medio, online);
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
