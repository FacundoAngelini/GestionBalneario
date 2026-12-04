package com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validación del cuerpo de POST /auth/usuario-olvidado (un error da 400, sin consultar la base). */
class UsuarioOlvidadoDTOTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void crear() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void emailValidoNoTieneErrores() {
        assertTrue(validator.validate(new UsuarioOlvidadoDTO("mgomez@example.com")).isEmpty());
    }

    @ParameterizedTest(name = "\"{0}\" es inválido")
    @ValueSource(strings = {"", "   ", "no-es-un-email", "a@b@c"})
    void emailVacioOMalFormadoTieneErrores(String email) {
        assertFalse(validator.validate(new UsuarioOlvidadoDTO(email)).isEmpty());
    }

    @Test
    void emailNuloTieneErrores() {
        assertFalse(validator.validate(new UsuarioOlvidadoDTO(null)).isEmpty());
    }
}
