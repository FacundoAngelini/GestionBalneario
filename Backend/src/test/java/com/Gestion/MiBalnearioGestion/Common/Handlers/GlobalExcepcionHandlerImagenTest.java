package com.Gestion.MiBalnearioGestion.Common.Handlers;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.io.IOException;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/** Respuestas de los errores de imágenes: 413 por tamaño, 400 por multipart mal armado, 415 por tipo de contenido y 502 por Cloudinary. */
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

    @Test
    void sinMultipartEs415() {
        ResponseEntity<ErrorResponse> r = handler.handleTipoDeContenido(
                new HttpMediaTypeNotSupportedException(MediaType.TEXT_PLAIN, java.util.List.of(MediaType.MULTIPART_FORM_DATA)), request);
        assertEquals(415, r.getStatusCode().value());
        assertTrue(r.getBody().getMessage().contains("multipart/form-data"));
    }

    @Test
    void multipartMalArmadoEs400() {
        ResponseEntity<ErrorResponse> r = handler.handleMultipart(new MultipartException("Failed to parse multipart servlet request"), request);
        assertEquals(400, r.getStatusCode().value());
        assertEquals("El formulario de la imagen está mal armado", r.getBody().getMessage());
    }

    @Test
    void springEligeElHandlerMasEspecifico() {
        // Lo que hace Spring en tiempo de ejecución: el archivo grande no cae en el handler genérico de multipart
        ExceptionHandlerMethodResolver resolver = new ExceptionHandlerMethodResolver(GlobalExcepcionHandler.class);
        Method grande = resolver.resolveMethodByThrowable(new MaxUploadSizeExceededException(5_242_880));
        Method multipart = resolver.resolveMethodByThrowable(new MultipartException("x"));
        Method tipo = resolver.resolveMethodByThrowable(new HttpMediaTypeNotSupportedException("x"));
        assertEquals("handleArchivoGrande", grande.getName());
        assertEquals("handleMultipart", multipart.getName());
        assertEquals("handleTipoDeContenido", tipo.getName());
    }
}
