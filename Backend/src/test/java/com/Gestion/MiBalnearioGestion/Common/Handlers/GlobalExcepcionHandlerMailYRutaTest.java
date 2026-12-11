package com.Gestion.MiBalnearioGestion.Common.Handlers;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailSendException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**una falla del SMTP es 502 (no 403) y una ruta inexistente es 404 (no 400). */
class GlobalExcepcionHandlerMailYRutaTest {

    private final GlobalExcepcionHandler handler = new GlobalExcepcionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/algo");

    @Test
    void fallaDelServidorDeCorreoEs502SinDetalles() {
        MailSendException ex = new MailSendException("Authentication failed: 535 smtp-relay.brevo.com");
        ResponseEntity<ErrorResponse> r = handler.handleMail(ex, request);
        assertEquals(502, r.getStatusCode().value());
        assertEquals("No se pudo enviar el correo", r.getBody().getMessage());
        assertFalse(r.getBody().getMessage().contains("brevo"));
        assertEquals("/api/v1/algo", r.getBody().getPath());
    }

    @Test
    void rutaInexistenteEs404() {
        ResponseEntity<ErrorResponse> r = handler.handleRutaInexistente(mock(NoResourceFoundException.class), request);
        assertEquals(404, r.getStatusCode().value());
        assertEquals("Ruta inexistente", r.getBody().getMessage());
    }

    @Test
    void springUsaEstosHandlers() {
        ExceptionHandlerMethodResolver resolver = new ExceptionHandlerMethodResolver(GlobalExcepcionHandler.class);
        Method mail = resolver.resolveMethodByThrowable(new MailSendException("x"));
        Method ruta = resolver.resolveMethodByThrowable(mock(NoResourceFoundException.class));
        assertEquals("handleMail", mail.getName());
        assertEquals("handleRutaInexistente", ruta.getName());
    }
}
