package com.Gestion.MiBalnearioGestion.Auth.JWT;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Chequeo al arrancar de JWT_SECRET: si es débil, la aplicación no inicia.
 * Los mensajes explican el motivo y cómo generar uno nuevo, sin mostrar el valor ni su largo.
 * Procedimiento de rotación: docs/integraciones.md, "Rotación de JWT_SECRET".
 */
public final class JwtSecretValidador {

    /** HMAC-SHA256 necesita una clave de al menos 256 bits. */
    public static final int BYTES_MINIMOS = 32;

    static final String COMO_GENERAR = "Generá uno con: openssl rand -base64 48";

    /**
     * Valores de ejemplo o de tutoriales. Se comparan por igualdad exacta (sin distinguir mayúsculas
     * y sin espacios al borde): un secreto real que contenga una de estas palabras no se rechaza.
     */
    private static final Set<String> VALORES_CONOCIDOS = Set.of(
            "jwt_token_generado",
            "changeme",
            "change-me",
            "secret",
            "jwt_secret",
            "jwt-secret",
            "secretkey",
            "your-256-bit-secret",
            "your-secret-key",
            "mysecretkey",
            "mysecretkeymysecretkeymysecretkeymysecretkey",
            "my-super-secret-key-for-jwt-signing-1234567890",
            "this-is-a-very-long-secret-key-for-jwt-signing",
            "0123456789abcdef0123456789abcdef",
            "00000000000000000000000000000000"
    );

    private JwtSecretValidador() {
    }

    /** @throws IllegalStateException si el secreto falta, está vacío, es de ejemplo o tiene menos de 32 bytes */
    public static void validar(String secreto) {
        if (secreto == null || secreto.isBlank()) {
            throw new IllegalStateException("JWT_SECRET no está configurado o está vacío. " + COMO_GENERAR);
        }
        if (VALORES_CONOCIDOS.contains(secreto.strip().toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException("JWT_SECRET tiene un valor de ejemplo conocido y no es seguro. " + COMO_GENERAR);
        }
        if (secreto.getBytes(StandardCharsets.UTF_8).length < BYTES_MINIMOS) {
            throw new IllegalStateException("JWT_SECRET es demasiado corto: necesita al menos " + BYTES_MINIMOS
                    + " bytes. " + COMO_GENERAR);
        }
    }
}
