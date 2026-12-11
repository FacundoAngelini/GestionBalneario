package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.MercadoPagoException;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Errores no previsto: el cliente recibe un mensaje genérico y un id; el detalle
 * (mensaje y pila) queda solo en el log del servidor, con ese mismo id.
 */
@ExtendWith(OutputCaptureExtension.class)
class GlobalExcepcionHandlerErrorInesperadoTest {

    private static final String DETALLE_INTERNO = "could not execute statement; SQL [select * from credenciales]";

    private final GlobalExcepcionHandler handler = new GlobalExcepcionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/reservas");

    @Test
    void runtimeExceptionDevuelveMensajeGenericoEIdNuncaElOriginal(CapturedOutput log) {
        ResponseEntity<ErrorResponse> r = handler.handleRuntime(new RuntimeException(DETALLE_INTERNO), request);

        assertEquals(500, r.getStatusCode().value());
        ErrorResponse cuerpo = r.getBody();
        assertEquals("Ocurrió un error inesperado", cuerpo.getMessage());
        assertEquals("/api/v1/reservas", cuerpo.getPath());
        assertNotNull(cuerpo.getIdError());
        assertTrue(cuerpo.getIdError().matches("[0-9a-f]{8}"), "id corto: 8 caracteres hex");
        assertFalse(cuerpo.toString().contains("credenciales"), "el mensaje original nunca sale");

        // El log tiene el mismo id, el mensaje original y la pila
        assertTrue(log.getAll().contains("[" + cuerpo.getIdError() + "]"));
        assertTrue(log.getAll().contains(DETALLE_INTERNO));
        assertTrue(log.getAll().contains("GlobalExcepcionHandlerErrorInesperadoTest"), "incluye el stack trace");
    }

    @Test
    void cadaErrorTieneSuPropioId() {
        String id1 = handler.handleRuntime(new RuntimeException("a"), request).getBody().getIdError();
        String id2 = handler.handleRuntime(new RuntimeException("b"), request).getBody().getIdError();
        assertNotEquals(id1, id2);
    }

    @Test
    void exceptionCheckedTambienEsGenericaConId() {
        ResponseEntity<ErrorResponse> r = handler.handleGeneral(new Exception(DETALLE_INTERNO), request);

        assertEquals(500, r.getStatusCode().value());
        assertEquals("Ocurrió un error inesperado", r.getBody().getMessage());
        assertNotNull(r.getBody().getIdError());
    }

    /** Antes daban 400 y una falla del código parecía un dato mal cargado. Pasa por Spring MVC: prueba qué handler elige. */
    @ParameterizedTest
    @ValueSource(classes = {NullPointerException.class, IllegalArgumentException.class})
    void unaFallaDelCodigoDa500ConIdYNo400(Class<? extends RuntimeException> tipo, CapturedOutput log) throws Exception {
        RuntimeException falla = tipo.getConstructor(String.class).newInstance(DETALLE_INTERNO);

        MockHttpServletResponse respuesta = MockMvcBuilders.standaloneSetup(new ControladorQueFalla(falla))
                .setControllerAdvice(handler).build()
                .perform(get("/prueba")).andReturn().getResponse();
        String cuerpo = respuesta.getContentAsString(StandardCharsets.UTF_8);

        assertEquals(500, respuesta.getStatus());
        assertTrue(cuerpo.contains("Ocurrió un error inesperado"), cuerpo);
        assertTrue(cuerpo.contains("idError"), cuerpo);
        assertFalse(cuerpo.contains("credenciales"), "el mensaje original nunca sale");
        assertTrue(log.getAll().contains(DETALLE_INTERNO));
    }

    @Test
    void unParametroMalFormadoSigueDando400ConSuNombre() throws Exception {
        // La conversión falla con IllegalArgumentException, pero Spring la envuelve y tiene su propio handler
        MockHttpServletResponse respuesta = MockMvcBuilders.standaloneSetup(new ControladorQueFalla(null))
                .setControllerAdvice(handler).build()
                .perform(get("/prueba/esto-no-es-un-uuid")).andReturn().getResponse();

        assertEquals(400, respuesta.getStatus());
        assertTrue(respuesta.getContentAsString(StandardCharsets.UTF_8).contains("El parámetro 'id' tiene un valor inválido"));
    }

    @RestController
    static class ControladorQueFalla {
        private final RuntimeException falla;

        ControladorQueFalla(RuntimeException falla) {
            this.falla = falla;
        }

        @GetMapping("/prueba")
        void fallar() {
            throw falla;
        }

        @GetMapping("/prueba/{id}")
        void buscar(@PathVariable("id") UUID id) {
        }
    }

    @Test
    void errorDeNegocioNoLlevaIdError() {
        ResponseEntity<ErrorResponse> r = handler.handleDatosInvalidos(
                new DatosInvalidoException("La fecha es inválida", "ReservaEntity"), request);

        assertEquals(400, r.getStatusCode().value());
        assertNull(r.getBody().getIdError());
    }

    @Test
    void jwtVencidoFueraDelFiltroDa401Generico() {
        ExpiredJwtException vencido = new ExpiredJwtException(null, null, "JWT expired 3600000 milliseconds ago at ...");

        ResponseEntity<ErrorResponse> r = handler.handleJwt(vencido, request);

        assertEquals(401, r.getStatusCode().value());
        assertEquals("La sesión no es válida o venció", r.getBody().getMessage());
    }

    @Test
    void mercadoPagoDa502SinLaRespuestaDeLaApi() {
        MercadoPagoException ex = new MercadoPagoException("Mercado Pago rechazó la preferencia {\"message\":\"invalid_auto_return\"}",
                new RuntimeException("causa"));

        ResponseEntity<ErrorResponse> r = handler.handleMercadoPago(ex, request);

        assertEquals(502, r.getStatusCode().value());
        assertEquals("No se pudo procesar el pago con Mercado Pago", r.getBody().getMessage());
        assertNull(r.getBody().getIdError());
    }

    @Test
    void responseStatusExceptionRespetaElStatusSinSuTexto() {
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.NOT_FOUND, DETALLE_INTERNO);

        ResponseEntity<ErrorResponse> r = handler.handleConStatus(ex, request);

        assertEquals(404, r.getStatusCode().value());
        assertFalse(r.getBody().getMessage().contains("credenciales"));
    }

    @Test
    void responseStatusException5xxEsErrorInesperadoConId() {
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, DETALLE_INTERNO);

        ResponseEntity<ErrorResponse> r = handler.handleConStatus(ex, request);

        assertEquals(500, r.getStatusCode().value());
        assertEquals("Ocurrió un error inesperado", r.getBody().getMessage());
        assertNotNull(r.getBody().getIdError());
    }
}
