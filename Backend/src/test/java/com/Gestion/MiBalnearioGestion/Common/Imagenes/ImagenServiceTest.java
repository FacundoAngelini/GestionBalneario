package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ImagenService con Cloudinary simulado: ningún test llama al servicio real.
 */
class ImagenServiceTest {

    static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D};
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '};

    private Cloudinary cloudinary;
    private Uploader uploader;
    private ImagenService servicio;

    @BeforeEach
    void preparar() {
        cloudinary = mock(Cloudinary.class);
        uploader = mock(Uploader.class);
        when(cloudinary.uploader()).thenReturn(uploader);
        servicio = new ImagenService(cloudinary, "arenadesk");
    }

    private static MockMultipartFile archivo(String nombre, String contentType, byte[] contenido) {
        return new MockMultipartFile("imagen", nombre, contentType, contenido);
    }

    // ---- Subir ----

    static Stream<Arguments> imagenesValidas() {
        return Stream.of(
                Arguments.of("JPG", JPG),
                Arguments.of("PNG", PNG),
                Arguments.of("WEBP", WEBP));
    }

    @ParameterizedTest(name = "{0} válido: se sube")
    @MethodSource("imagenesValidas")
    @SuppressWarnings("unchecked")
    void subeLosFormatosPermitidos(String formato, byte[] contenido) throws IOException {
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of(
                "secure_url", "https://res.cloudinary.com/demo/image/upload/arenadesk/productos/abc.jpg",
                "public_id", "arenadesk/productos/abc"));

        // Nombre y content-type engañosos a propósito: solo cuentan los bytes.
        ImagenSubida subida = servicio.subir(archivo("foto.bin", "application/octet-stream", contenido), "productos");

        assertEquals("https://res.cloudinary.com/demo/image/upload/arenadesk/productos/abc.jpg", subida.url());
        assertEquals("arenadesk/productos/abc", subida.idCloudinary());

        ArgumentCaptor<Object> bytes = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Map> opciones = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(bytes.capture(), opciones.capture());
        assertArrayEquals(contenido, (byte[]) bytes.getValue());
        assertEquals("arenadesk/productos", opciones.getValue().get("folder"));
        assertEquals("image", opciones.getValue().get("resource_type"));
        assertEquals("jpg,png,webp", opciones.getValue().get("allowed_formats"));
        assertEquals(false, opciones.getValue().get("use_filename"));
        assertEquals(false, opciones.getValue().get("overwrite"));
    }

    static Stream<Arguments> archivosFalsos() {
        byte[] pdf = "%PDF-1.7\n%âãÏÓ\n1 0 obj".getBytes(StandardCharsets.ISO_8859_1);
        byte[] texto = "esto no es una imagen".getBytes(StandardCharsets.UTF_8);
        byte[] gif = "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.ISO_8859_1);
        byte[] riffNoWebp = {'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'A', 'V', 'E'}; // audio WAV
        byte[] jpgCortado = {(byte) 0xFF, (byte) 0xD8};
        byte[] html = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        return Stream.of(
                Arguments.of("PDF renombrado a .jpg", "factura.jpg", "image/jpeg", pdf),
                Arguments.of("texto renombrado a .png", "foto.png", "image/png", texto),
                Arguments.of("GIF real", "anim.gif", "image/gif", gif),
                Arguments.of("WAV (RIFF sin WEBP) como .webp", "foto.webp", "image/webp", riffNoWebp),
                Arguments.of("JPG incompleto", "foto.jpg", "image/jpeg", jpgCortado),
                Arguments.of("SVG con script como .png", "foto.png", "image/png", html));
    }

    @ParameterizedTest(name = "{0}: rechazado sin llamar a Cloudinary")
    @MethodSource("archivosFalsos")
    void rechazaArchivosQueNoSonImagenesPermitidas(String caso, String nombre, String contentType, byte[] contenido) {
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class,
                () -> servicio.subir(archivo(nombre, contentType, contenido), "productos"));
        assertEquals("el archivo no es una imagen JPG, PNG o WEBP", ex.getMessage());
        verifyNoInteractions(uploader);
    }

    @Test
    void rechazaArchivoVacio() {
        assertThrows(DatosInvalidoException.class,
                () -> servicio.subir(archivo("vacia.jpg", "image/jpeg", new byte[0]), "productos"));
        verifyNoInteractions(uploader);
    }

    @Test
    void rechazaArchivoNulo() {
        assertThrows(DatosInvalidoException.class, () -> servicio.subir(null, "productos"));
        verifyNoInteractions(uploader);
    }

    @Test
    void rechazaMasDe5MB() {
        byte[] grande = Arrays.copyOf(JPG, (int) ImagenService.TAMANIO_MAXIMO + 1);
        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class,
                () -> servicio.subir(archivo("grande.jpg", "image/jpeg", grande), "productos"));
        assertEquals("la imagen supera los 5 MB", ex.getMessage());
        verifyNoInteractions(uploader);
    }

    @Test
    void aceptaExactamente5MB() throws IOException {
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("secure_url", "https://x", "public_id", "id"));
        byte[] limite = Arrays.copyOf(PNG, (int) ImagenService.TAMANIO_MAXIMO);
        assertDoesNotThrow(() -> servicio.subir(archivo("limite.png", "image/png", limite), "productos"));
    }

    @ParameterizedTest(name = "subcarpeta ''{0}'': rechazada")
    @ValueSource(strings = {"", "../otra", "Productos", "a/b", "con espacio"})
    void rechazaSubcarpetasInvalidas(String subcarpeta) {
        assertThrows(IllegalArgumentException.class, () -> servicio.subir(archivo("a.jpg", "image/jpeg", JPG), subcarpeta));
        verifyNoInteractions(uploader);
    }

    @Test
    void falloDeCloudinaryAlSubirEsImagenExterna() throws IOException {
        when(uploader.upload(any(), anyMap())).thenThrow(new IOException("timeout"));
        assertThrows(ImagenExternaException.class,
                () -> servicio.subir(archivo("a.jpg", "image/jpeg", JPG), "productos"));
    }

    @Test
    void errorDelSdkAlSubirEsImagenExterna() throws IOException {
        when(uploader.upload(any(), anyMap())).thenThrow(new RuntimeException("Invalid image file"));
        assertThrows(ImagenExternaException.class,
                () -> servicio.subir(archivo("a.jpg", "image/jpeg", JPG), "productos"));
    }

    @Test
    void respuestaIncompletaDeCloudinaryEsImagenExterna() throws IOException {
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("public_id", "id"));
        assertThrows(ImagenExternaException.class,
                () -> servicio.subir(archivo("a.jpg", "image/jpeg", JPG), "productos"));
    }

    // ---- Borrar ----

    @Test
    @SuppressWarnings("unchecked")
    void borraLaImagen() throws IOException {
        when(uploader.destroy(eq("arenadesk/productos/abc"), anyMap())).thenReturn(Map.of("result", "ok"));

        assertDoesNotThrow(() -> servicio.borrar("arenadesk/productos/abc"));

        ArgumentCaptor<Map> opciones = ArgumentCaptor.forClass(Map.class);
        verify(uploader).destroy(eq("arenadesk/productos/abc"), opciones.capture());
        assertEquals("image", opciones.getValue().get("resource_type"));
        assertEquals(true, opciones.getValue().get("invalidate"));
    }

    @Test
    void borrarUnaImagenQueNoExisteNoEsError() throws IOException {
        when(uploader.destroy(anyString(), anyMap())).thenReturn(Map.of("result", "not found"));
        assertDoesNotThrow(() -> servicio.borrar("arenadesk/productos/inexistente"));
    }

    @Test
    void respuestaInesperadaAlBorrarEsImagenExterna() throws IOException {
        when(uploader.destroy(anyString(), anyMap())).thenReturn(Map.of("result", "error"));
        assertThrows(ImagenExternaException.class, () -> servicio.borrar("arenadesk/productos/abc"));
    }

    @Test
    void falloDeCloudinaryAlBorrarEsImagenExterna() throws IOException {
        when(uploader.destroy(anyString(), anyMap())).thenThrow(new IOException("timeout"));
        assertThrows(ImagenExternaException.class, () -> servicio.borrar("arenadesk/productos/abc"));
    }

    @ParameterizedTest(name = "id ''{0}'': rechazado")
    @ValueSource(strings = {"", "   "})
    void borrarSinIdSeRechaza(String id) {
        assertThrows(DatosInvalidoException.class, () -> servicio.borrar(id));
        verifyNoInteractions(uploader);
    }
}
