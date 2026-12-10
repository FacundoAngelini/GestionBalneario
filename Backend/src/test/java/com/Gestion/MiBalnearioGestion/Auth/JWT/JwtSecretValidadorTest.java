package com.Gestion.MiBalnearioGestion.Auth.JWT;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.security.SecureRandom;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/** Chequeo al arrancar de JWT_SECRET: con un secreto débil la aplicación no inicia. */
class JwtSecretValidadorTest {

    private static String secretoAleatorio() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes); // igual que openssl rand -base64 48
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    void fallaSiFaltaOEstaVacio(String secreto) {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> JwtSecretValidador.validar(secreto));
        assertTrue(ex.getMessage().contains("vacío"));
        assertTrue(ex.getMessage().contains("openssl rand -base64 48"));
    }

    @Test
    void fallaSiTieneMenosDe32Bytes() {
        String corto = "a1B2c3D4e5F6g7H8i9J0k1L2m3N4o5P"; // 31 bytes
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> JwtSecretValidador.validar(corto));
        assertTrue(ex.getMessage().contains("corto"));
        assertFalse(ex.getMessage().contains(corto), "nunca imprime el secreto");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "jwt_token_generado",                           // el de .envExample
            "JWT_TOKEN_GENERADO",                           // sin distinguir mayúsculas
            "  changeme  ",                                 // sin espacios al borde
            "mySecretKeymySecretKeymySecretKeymySecretKey"  // de tutorial y con más de 32 bytes
    })
    void fallaSiEsUnValorDeEjemplo(String secreto) {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> JwtSecretValidador.validar(secreto));
        assertTrue(ex.getMessage().contains("ejemplo"));
        assertFalse(ex.getMessage().contains(secreto.strip()), "nunca imprime el secreto");
    }

    @Test
    void unSecretoRealQueContieneUnaPalabraDeEjemploPasa() {
        // Igualdad exacta, no texto contenido: "secret" dentro de un valor largo no lo invalida
        assertDoesNotThrow(() -> JwtSecretValidador.validar("secret" + secretoAleatorio()));
    }

    @Test
    void pasaConUnSecretoGeneradoComoIndicaLaDocumentacion() {
        assertDoesNotThrow(() -> JwtSecretValidador.validar(secretoAleatorio()));
    }

    @Test
    void cuentaBytesNoCaracteres() {
        // 16 caracteres "ñ" son 32 bytes en UTF-8: alcanza para HMAC-SHA256
        assertDoesNotThrow(() -> JwtSecretValidador.validar("ñ".repeat(16)));
    }
}
