package com.Gestion.MiBalnearioGestion.Common.Handlers;

import jakarta.persistence.LockTimeoutException;
import jakarta.persistence.PessimisticLockException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Espera de un bloqueo que venció, deadlock o fila que modificó otra operación: 409 con mensaje genérico e id.
 * Pasa por Spring MVC (sin levantar la aplicación) para comprobar también qué handler elige.
 */
@ExtendWith(OutputCaptureExtension.class)
class GlobalExcepcionHandlerConcurrenciaTest {

    private static final String DETALLE_INTERNO =
            "could not execute statement [Lock wait timeout exceeded] [select * from reservas for update]";

    static Stream<RuntimeException> fallasDeConcurrencia() {
        return Stream.of(
                new CannotAcquireLockException(DETALLE_INTERNO),
                new PessimisticLockingFailureException(DETALLE_INTERNO),
                new ObjectOptimisticLockingFailureException(DETALLE_INTERNO, null),
                // EntityManager.refresh no pasa por la traducción de Spring
                new PessimisticLockException(DETALLE_INTERNO),
                new LockTimeoutException(DETALLE_INTERNO));
    }

    @ParameterizedTest
    @MethodSource("fallasDeConcurrencia")
    void da409ConIdYSinDetallesInternos(RuntimeException falla, CapturedOutput log) throws Exception {
        var respuesta = MockMvcBuilders.standaloneSetup(new ControladorQueFalla(falla))
                .setControllerAdvice(new GlobalExcepcionHandler())
                .build()
                .perform(get("/prueba"))
                .andReturn().getResponse();

        String cuerpo = respuesta.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(409, respuesta.getStatus());
        assertTrue(cuerpo.contains(GlobalExcepcionHandler.MENSAJE_CONCURRENCIA), cuerpo);
        assertFalse(cuerpo.contains("reservas"), "el SQL no sale en la respuesta");
        assertFalse(cuerpo.contains("Lock"), "el texto de Hibernate o MySQL no sale en la respuesta");

        var id = java.util.regex.Pattern.compile("\"idError\":\"([0-9a-f]{8})\"").matcher(cuerpo);
        assertTrue(id.find(), cuerpo);
        // El mismo id está en el log, junto con el detalle
        assertTrue(log.getAll().contains("[" + id.group(1) + "]"));
        assertTrue(log.getAll().contains(DETALLE_INTERNO));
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
    }
}
