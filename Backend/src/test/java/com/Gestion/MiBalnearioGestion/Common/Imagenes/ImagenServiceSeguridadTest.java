package com.Gestion.MiBalnearioGestion.Common.Imagenes;

import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Los @PreAuthorize de ImagenService: subir y borrar, solo ADMIN y GERENTE.
 *
 * Contexto de Spring mínimo con la seguridad por método y Cloudinary simulado (sin red).
 */
@SpringJUnitConfig(ImagenServiceSeguridadTest.Config.class)
class ImagenServiceSeguridadTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean Uploader uploader() { return mock(Uploader.class); }
        @Bean Cloudinary cloudinary(Uploader uploader) {
            Cloudinary c = mock(Cloudinary.class);
            when(c.uploader()).thenReturn(uploader);
            return c;
        }
        @Bean ImagenService imagenService(Cloudinary c) { return new ImagenService(c, "arenadesk"); }
    }

    @Autowired private IImagenService servicio;
    @Autowired private Uploader uploader;

    private static final MockMultipartFile PNG =
            new MockMultipartFile("imagen", "a.png", "image/png", ImagenServiceTest.PNG);

    @BeforeEach
    void prepararFalso() throws IOException {
        reset(uploader);
        when(uploader.upload(any(), anyMap())).thenReturn(Map.of("secure_url", "https://x", "public_id", "id"));
        when(uploader.destroy(anyString(), anyMap())).thenReturn(Map.of("result", "ok"));
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "usuario", null, List.of(new SimpleGrantedAuthority(rol))));
    }

    @ParameterizedTest(name = "{0}: puede subir y borrar")
    @ValueSource(strings = {"ROLE_ADMIN", "ROLE_GERENTE"})
    void adminYGerentePueden(String rol) {
        loguearComo(rol);
        assertDoesNotThrow(() -> servicio.subir(PNG, "productos"));
        assertDoesNotThrow(() -> servicio.borrar("arenadesk/productos/id"));
    }

    @ParameterizedTest(name = "{0}: 403")
    @ValueSource(strings = {"ROLE_CAJERO", "ROLE_MOZO", "ROLE_REPARTIDOR", "ROLE_COCINERO",
            "ROLE_ADMINISTRACION", "ROLE_CARPERO", "ROLE_EMPLEADO", "ROLE_CLIENTE"})
    void elRestoNoPuede(String rol) {
        loguearComo(rol);
        assertThrows(AccessDeniedException.class, () -> servicio.subir(PNG, "productos"));
        assertThrows(AccessDeniedException.class, () -> servicio.borrar("arenadesk/productos/id"));
        verifyNoInteractions(uploader);
    }

    @Test
    void sinSesionNoSePuede() {
        // Sin usuario: Spring lanza un error de autenticación o acceso (401 o 403 en la API)
        assertThrows(RuntimeException.class, () -> servicio.subir(PNG, "productos"));
        assertThrows(RuntimeException.class, () -> servicio.borrar("arenadesk/productos/id"));
        verifyNoInteractions(uploader);
    }
}
