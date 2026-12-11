package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Security.ContextoSeguridadMinimo.Resultado;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Swagger (E.1): apagado por defecto, y solo se puede ver sin sesión con SWAGGER_ENABLED=true. */
class SwaggerSeguridadTest {

    @Nested
    @SpringJUnitWebConfig(ContextoSeguridadMinimo.class)
    @TestPropertySource(properties = "springdoc.api-docs.enabled=false")
    class Apagado {
        @Autowired @Qualifier("springSecurityFilterChain") private Filter seguridad;

        @ParameterizedTest
        @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs/swagger-config", "/v3/api-docs.yaml",
                "/swagger-ui.html", "/swagger-ui/index.html", "/webjars/swagger-ui/index.html"})
        void sinTokenDa401(String ruta) throws Exception {
            Resultado resultado = ContextoSeguridadMinimo.pedirSinToken(seguridad, "GET", ruta);
            assertFalse(resultado.paso());
            assertEquals(401, resultado.respuesta().getStatus());
        }
    }

    @Nested
    @SpringJUnitWebConfig(ContextoSeguridadMinimo.class)
    @TestPropertySource(properties = "springdoc.api-docs.enabled=true")
    class Encendido {
        @Autowired @Qualifier("springSecurityFilterChain") private Filter seguridad;

        @ParameterizedTest
        @ValueSource(strings = {"/v3/api-docs", "/v3/api-docs/swagger-config", "/swagger-ui.html", "/swagger-ui/index.html"})
        void seVeSinToken(String ruta) throws Exception {
            assertTrue(ContextoSeguridadMinimo.pedirSinToken(seguridad, "GET", ruta).paso());
        }

        @Test
        void noAbreNadaMas() throws Exception {
            assertFalse(ContextoSeguridadMinimo.pedirSinToken(seguridad, "GET", "/api/v1/clientes").paso());
            assertFalse(ContextoSeguridadMinimo.pedirSinToken(seguridad, "POST", "/v3/api-docs").paso());
        }
    }

    /** application.yaml: sin la variable, las dos propiedades de springdoc quedan en false. */
    @Test
    void elYamlLoApagaPorDefecto() throws Exception {
        for (String propiedad : new String[]{"springdoc.api-docs.enabled", "springdoc.swagger-ui.enabled"}) {
            assertEquals("false", resolver(Map.of(), propiedad));
            assertEquals("true", resolver(Map.of("SWAGGER_ENABLED", "true"), propiedad));
        }
    }

    /** SWAGGER_ENABLED vacía: springdoc la tomaría como encendida, así que el backend no tiene que arrancar. */
    @Test
    void conLaVariableVaciaNoArranca() {
        try (AnnotationConfigWebApplicationContext contexto = new AnnotationConfigWebApplicationContext()) {
            contexto.setServletContext(new MockServletContext());
            contexto.getEnvironment().getPropertySources()
                    .addFirst(new MapPropertySource("variables", Map.of("springdoc.api-docs.enabled", "")));
            contexto.register(ContextoSeguridadMinimo.class);
            BeansException error = assertThrows(BeansException.class, contexto::refresh);
            assertTrue(error.getMessage().contains("[boolean]") || error.getMessage().contains("'boolean'"), error.getMessage());
        }
    }

    private static String resolver(Map<String, Object> variables, String propiedad) throws Exception {
        MutablePropertySources fuentes = new MutablePropertySources();
        fuentes.addLast(new MapPropertySource("variables", variables));
        new YamlPropertySourceLoader().load("yaml", new ClassPathResource("application.yaml")).forEach(fuentes::addLast);
        return new PropertySourcesPropertyResolver(fuentes).getProperty(propiedad);
    }
}
