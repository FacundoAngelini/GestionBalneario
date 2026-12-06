package com.Gestion.MiBalnearioGestion.Productos.DTO;

import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProdcuto;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Validación del cuerpo de POST y PUT /productos (un error da 400, sin consultar la base). */
class ProductoDTOTest {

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

    private static ProductoDTO producto(String nombre, Double precio) {
        ProductoDTO dto = new ProductoDTO();
        dto.setNombre(nombre);
        dto.setPrecio(precio);
        dto.setCategoria(ECategoriaProdcuto.POSTRES);
        return dto;
    }

    private static Set<String> mensajes(ProductoDTO dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    @Test
    void productoValidoSinDisponibilidadNoTieneErrores() {
        // La disponibilidad es opcional: al crear, vacía significa disponible
        assertTrue(validator.validate(producto("Flan", 0.01)).isEmpty());
    }

    @ParameterizedTest(name = "precio {0}: mayor a 0")
    @ValueSource(doubles = {0.0, -1.0, 0.009})
    void precioCeroONegativoTieneError(double precio) {
        assertEquals(Set.of("El precio debe ser mayor a 0."), mensajes(producto("Flan", precio)));
    }

    @Test
    void precioNuloTieneError() {
        assertEquals(Set.of("El precio es obligatorio."), mensajes(producto("Flan", null)));
    }

    @Test
    void nombreDeUnCaracterTieneError() {
        assertEquals(Set.of("El nombre debe tener al menos 2 caracteres."), mensajes(producto("F", 100.0)));
    }

    @Test
    void nombreDe101CaracteresTieneErrorYDe100No() {
        assertEquals(Set.of("El nombre no puede superar los 100 caracteres."), mensajes(producto("a".repeat(101), 100.0)));
        assertTrue(mensajes(producto("a".repeat(100), 100.0)).isEmpty());
    }

    @Test
    void nombreDeSoloEspaciosEsObligatorio() {
        // Recortado queda vacío: "obligatorio" (y también "al menos 2")
        assertTrue(mensajes(producto("    ", 100.0)).contains("El nombre es obligatorio."));
    }

    @Test
    void elNombreSeRecortaAntesDeValidar() {
        ProductoDTO dto = producto("   F  ", 100.0);
        assertEquals("F", dto.getNombre());
        assertEquals(Set.of("El nombre debe tener al menos 2 caracteres."), mensajes(dto));
    }

    @Test
    void elPublicIdDelCuerpoSeIgnoraYElNombreLlegaRecortado() {
        String json = """
                {"publicId":"b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e","nombre":"  Flan casero ","precio":3500,
                 "categoria":"POSTRES","productoDisponible":false}
                """;
        ProductoDTO dto = JsonMapper.builder().build().readValue(json, ProductoDTO.class);

        assertNull(dto.getPublicId());
        assertEquals("Flan casero", dto.getNombre());
    }

    @Test
    void laFotoUrlSeIgnoraEnLaEntradaYSaleEnLaRespuesta() {
        JsonMapper json = JsonMapper.builder().build();
        ProductoDTO entrada = json.readValue("""
                {"nombre":"Flan","precio":3500,"categoria":"POSTRES","fotoUrl":"https://evil/x.jpg"}
                """, ProductoDTO.class);
        assertNull(entrada.getFotoUrl());

        ProductoDTO salida = producto("Flan", 3500.0);
        salida.setFotoUrl("https://res.cloudinary.com/x/flan.png");
        String texto = json.writeValueAsString(salida);
        assertTrue(texto.contains("\"fotoUrl\":\"https://res.cloudinary.com/x/flan.png\""), texto);
        // El id de Cloudinary es interno: no existe en el DTO
        assertFalse(texto.contains("IdCloudinary"), texto);
    }
}
