package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** Validación de imágenes compartida por ImagenService y las fotos del DNI (G.3). */
class ValidadorImagenTest {

    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
    private static final byte[] GIF = {'G', 'I', 'F', '8', '9', 'a'};
    private static final ValidadorImagen.Textos FRENTE =
            new ValidadorImagen.Textos("la foto del frente", "la foto del frente", "la foto del frente");

    @Test
    void detectaElTipoRealPorLaFirma() {
        assertEquals("image/jpeg", ValidadorImagen.tipoContenido(JPG));
        assertEquals("image/png", ValidadorImagen.tipoContenido(PNG));
        assertEquals("image/webp", ValidadorImagen.tipoContenido(WEBP));
        assertNull(ValidadorImagen.tipoContenido(GIF));
        assertNull(ValidadorImagen.tipoContenido(new byte[]{(byte) 0xFF}));
        assertNull(ValidadorImagen.tipoContenido(null));
    }

    @Test
    void ignoraElContentTypeQueMandaElCliente() {
        var archivo = new MockMultipartFile("frente", "foto.jpg", "image/jpeg", GIF);
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class,
                () -> ValidadorImagen.leerYValidar(archivo, "X", FRENTE));
        assertEquals("la foto del frente no es una imagen JPG, PNG o WEBP", ex.getMessage());

        var png = new MockMultipartFile("frente", "foto.gif", "image/gif", PNG);
        assertEquals("image/png", ValidadorImagen.leerYValidar(png, "X", FRENTE).tipoContenido());
    }

    @Test
    void vacioYFaltanteSonElMismoError() {
        assertEquals("no se recibió la foto del frente",
                assertThrows(DatosInvalidoException.class, () -> ValidadorImagen.leerYValidar(null, "X", FRENTE)).getMessage());
        var vacio = new MockMultipartFile("frente", new byte[0]);
        assertEquals("no se recibió la foto del frente",
                assertThrows(DatosInvalidoException.class, () -> ValidadorImagen.leerYValidar(vacio, "X", FRENTE)).getMessage());
    }

    @Test
    void elLimiteEsDe5MbExactos() {
        var limite = new MockMultipartFile("f", Arrays.copyOf(JPG, (int) ValidadorImagen.TAMANIO_MAXIMO));
        assertDoesNotThrow(() -> ValidadorImagen.leerYValidar(limite, "X", FRENTE));

        var grande = new MockMultipartFile("f", Arrays.copyOf(JPG, (int) ValidadorImagen.TAMANIO_MAXIMO + 1));
        assertEquals("la foto del frente supera los 5 MB",
                assertThrows(DatosInvalidoException.class, () -> ValidadorImagen.leerYValidar(grande, "X", FRENTE)).getMessage());
    }

    @Test
    void losTextosPorOmisionSonLosDeSiempre() {
        assertEquals("no se recibió ninguna imagen",
                assertThrows(DatosInvalidoException.class, () -> ValidadorImagen.leerYValidar(null, "X")).getMessage());
    }
}
