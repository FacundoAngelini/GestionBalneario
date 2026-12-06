package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

/** Respuestas de los errores de imágenes: 413 por tamaño y 502 por Cloudinary, sin detalles internos. */
class GlobalExcepcionHandlerImagenTest {

    private final GlobalExcepcionHandler handler = new GlobalExcepcionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/algo");

    @Test
    void archivoDemasiadoGrandeEs413() {
        ResponseEntity<ErrorResponse> r = handler.handleArchivoGrande(new MaxUploadSizeExceededException(5_242_880), request);
        assertEquals(413, r.getStatusCode().value());
        assertEquals("La imagen supera los 5 MB", r.getBody().getMessage());
    }

    @Test
    void falloDeCloudinaryEs502SinDetalles() {
        ImagenExternaException ex = new ImagenExternaException("Cloudinary no pudo subir la imagen",
                new IOException("api_secret inválido para cloud demo"));
        ResponseEntity<ErrorResponse> r = handler.handleImagenExterna(ex, request);
        assertEquals(502, r.getStatusCode().value());
        assertFalse(r.getBody().getMessage().contains("Cloudinary"));
        assertFalse(r.getBody().getMessage().contains("api_secret"));
    }
}
