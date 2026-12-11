package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExcepcionHandlerConflictoTest {

    @Test
    void devuelve409ParaUnConflictoDeEstado() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/pedidos/mesa");

        ResponseEntity<ErrorResponse> respuesta =
                new GlobalExcepcionHandler().handleConflictoEstado(
                        new ConflictoEstadoException("La mesa ya tiene una cuenta."), request);

        assertEquals(HttpStatus.CONFLICT, respuesta.getStatusCode());
        assertEquals(409, respuesta.getBody().getStatus());
    }
}
