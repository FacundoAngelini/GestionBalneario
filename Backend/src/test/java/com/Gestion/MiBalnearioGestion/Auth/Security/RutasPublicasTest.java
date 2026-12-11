package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Security.ContextoSeguridadMinimo.Resultado;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Matriz de seguridad (E.1): recorre todos los endpoints registrados y verifica que, sin token, solo
 * responda la lista pública de acá. Un endpoint nuevo queda cubierto solo, sin tocar este test.
 *
 * Si falla al agregar un endpoint: ponerle @PreAuthorize. Sumarlo a PUBLICAS solo si de verdad tiene que
 * verse sin sesión, con su justificación en docs/roles-y-permisos.md.
 */
@SpringJUnitWebConfig(ContextoSeguridadMinimo.class)
@TestPropertySource(properties = "springdoc.api-docs.enabled=false")
class RutasPublicasTest {

    /** Copia a propósito de la lista de SecurityConfig: abrir una ruta obliga a cambiar los dos lugares. */
    static final Set<String> PUBLICAS = new TreeSet<>(Set.of(
            "POST /api/v1/auth/login",
            "POST /api/v1/auth/register",
            "POST /api/v1/auth/refresh",
            "POST /api/v1/auth/contrasenia-olvidada",
            "POST /api/v1/auth/resetear-contrasenia",
            "POST /api/v1/auth/usuario-olvidado",
            "POST /api/v1/auth/reactivacion",
            "POST /api/v1/public/webhooks/mercadopago",
            "GET /api/v1/productos/disponibles",
            "GET /api/v1/recursos/catalogo",
            "GET /api/v1/temporada",
            "GET /api/v1/galeria",
            "GET /api/v1/mapa"));

    @Autowired @Qualifier("springSecurityFilterChain") private Filter seguridad;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping rutas;

    private final JsonMapper json = JsonMapper.builder().build();

    static Set<String> publicas() {
        return PUBLICAS;
    }

    /** "GET /api/v1/reservas/{id}" → método del controlador, para todos los endpoints registrados. */
    private Map<String, HandlerMethod> endpoints() {
        Map<String, HandlerMethod> endpoints = new TreeMap<>();
        rutas.getHandlerMethods().forEach((info, metodo) -> {
            Set<RequestMethod> verbos = info.getMethodsCondition().getMethods();
            assertFalse(verbos.isEmpty(), metodo + " acepta cualquier método HTTP: declarar uno");
            for (RequestMethod verbo : verbos) {
                for (String ruta : info.getPatternValues()) {
                    endpoints.put(verbo + " " + ruta, metodo);
                }
            }
        });
        assertTrue(endpoints.size() > 100, "el test no está viendo los controladores: " + endpoints.size());
        return endpoints;
    }

    private Resultado pedirSinToken(String endpoint) throws Exception {
        String[] partes = endpoint.split(" ", 2);
        // Las variables de la ruta no importan: la seguridad corre antes de convertirlas
        String ruta = partes[1].replaceAll("\\{[^/]+}", "11111111-1111-1111-1111-111111111111");
        return ContextoSeguridadMinimo.pedirSinToken(seguridad, partes[0], ruta);
    }

    @Test
    void sinTokenSoloPasanLasRutasPublicas() throws Exception {
        Set<String> abiertas = new TreeSet<>();
        for (String endpoint : endpoints().keySet()) {
            Resultado resultado = pedirSinToken(endpoint);
            if (resultado.paso()) {
                abiertas.add(endpoint);
                continue;
            }
            assertEquals(401, resultado.respuesta().getStatus(), endpoint);
            JsonNode cuerpo = json.readTree(resultado.respuesta().getContentAsString());
            assertEquals(Set.of("status", "message", "path", "timestamp"), Set.copyOf(cuerpo.propertyNames()),
                    endpoint + " tiene que responder con la forma de ErrorResponse");
        }
        assertEquals(PUBLICAS, abiertas);
    }

    @ParameterizedTest
    @MethodSource("publicas")
    void laRutaPublicaExisteYNingunPreAuthorizeLaCierra(String endpoint) throws Exception {
        HandlerMethod metodo = endpoints().get(endpoint);
        assertNotNull(metodo, "no hay ningún controlador para " + endpoint);
        assertTrue(pedirSinToken(endpoint).paso());
        PreAuthorize permiso = preAuthorize(metodo);
        assertTrue(permiso == null || "permitAll()".equals(permiso.value()), endpoint + " tiene un permiso que la cierra");
    }

    /** Con token pero sin @PreAuthorize, un endpoint queda abierto a cualquier cliente: la matriz no lo ve. */
    @Test
    void todoEndpointNoPublicoDeclaraQuienPuedeUsarlo() {
        List<String> sinDeclarar = new ArrayList<>();
        endpoints().forEach((endpoint, metodo) -> {
            PreAuthorize permiso = preAuthorize(metodo);
            if (!PUBLICAS.contains(endpoint) && (permiso == null || permiso.value().contains("permitAll"))) {
                sinDeclarar.add(endpoint);
            }
        });
        assertEquals(List.of(), sinDeclarar, "endpoints con sesión sin @PreAuthorize, o con permitAll()");
    }

    private static PreAuthorize preAuthorize(HandlerMethod metodo) {
        PreAuthorize delMetodo = AnnotatedElementUtils.findMergedAnnotation(metodo.getMethod(), PreAuthorize.class);
        return delMetodo != null ? delMetodo
                : AnnotatedElementUtils.findMergedAnnotation(metodo.getBeanType(), PreAuthorize.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Otro método sobre una ruta pública
            "PUT /api/v1/temporada", "POST /api/v1/galeria", "PUT /api/v1/mapa", "DELETE /api/v1/mapa",
            "GET /api/v1/auth/login", "GET /api/v1/public/webhooks/mercadopago",
            // Rutas vecinas o inexistentes: antes las abrían los comodines
            "POST /api/v1/auth/logout", "GET /api/v1/recursos/disponibles", "GET /api/v1/productos/disponibles/otra",
            "POST /api/v1/auth/ruta-nueva", "GET /api/v1/public/ruta-nueva", "GET /error", "GET /ruta-inexistente"})
    void loQueNoEstaEnLaListaPideToken(String pedido) throws Exception {
        Resultado resultado = pedirSinToken(pedido);
        assertFalse(resultado.paso());
        assertEquals(401, resultado.respuesta().getStatus());
    }
}
