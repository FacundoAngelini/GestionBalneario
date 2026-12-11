package com.Gestion.MiBalnearioGestion.Common.Configuracion.OpenApi;

import com.Gestion.MiBalnearioGestion.Common.Handlers.ErrorResponse;
import com.Gestion.MiBalnearioGestion.Pagos.Controladores.WebhookController;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Documentación OpenAPI. Nada de esto cambia cómo responde la API: solo se usa al generar el documento. */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_JWT = "BearerAuth";

    /** Orden de los grupos en Swagger UI. Uno que no esté en la lista queda al final. */
    private static final List<String> ORDEN_TAGS = List.of(
            "Auth Controller", "Perfil de usuario",
            "Cliente Controller", "Gestión de clientes", "Solicitudes de clientes", "Cambio de DNI",
            "Empleado Controller", "Sector Controller",
            "Reserva Controller", "Cobros de reservas", "Cancelación de reservas pagadas", "Temporada",
            "Recurso Base Controller", "Carpa Controller", "Sombrilla Controller", "Cochera Controller",
            "Mesa Controller", "Cancha Controller", "Pileta Controller", "Lote de Recursos",
            "Precio Recurso Controller", "Ajuste masivo de precios",
            "Pedido Controller", "Producto Controller",
            "Pago Controller", "Pagos a devolver", "Ticket Controller", "Configuración de pagos", "Webhooks Públicos",
            "Galeria Controller", "Mapa Controller");

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("ArenaDesk")
                        .version("1.1.0")
                        .description("API de gestión de un balneario: reservas de carpas, sombrillas y cocheras, "
                                + "cobros, clientes, empleados y pedidos gastronómicos con pago online por Mercado Pago."))
                // Le dice a Swagger que use el esquema de seguridad globalmente
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT))
                // Define el componente de seguridad para que sepa que es un JWT Bearer
                .components(new Components()
                        .addSecuritySchemes(ESQUEMA_JWT,
                                new SecurityScheme()
                                        .name(ESQUEMA_JWT)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Pegá solo el token de acceso que devuelve el login. "
                                                + "Swagger UI ya agrega la palabra Bearer.")));
    }

    /**
     * Agrega las respuestas comunes (401, 403 y 500) donde faltan y pone ErrorResponse como cuerpo de los errores.
     * Una respuesta escrita en el controlador conserva su descripción.
     */
    @Bean
    public OperationCustomizer respuestasComunes() {
        return (operacion, metodo) -> {
            // El webhook responde sus errores sin cuerpo y ya los documenta
            if (metodo.getBeanType() == WebhookController.class) {
                return operacion;
            }
            if (operacion.getResponses() == null) {
                operacion.setResponses(new ApiResponses());
            }
            ApiResponses respuestas = operacion.getResponses();
            if (!esPublico(operacion)) {
                respuestas.putIfAbsent("401", new ApiResponse().description("Sin sesión, o token inválido o vencido"));
                if (exigePermiso(metodo)) {
                    respuestas.putIfAbsent("403", new ApiResponse().description("Sin permiso para esta operación"));
                }
            }
            respuestas.putIfAbsent("500", new ApiResponse()
                    .description("Error inesperado. El idError permite buscarlo en el log del servidor"));

            respuestas.forEach((codigo, respuesta) -> {
                boolean esError = codigo.startsWith("4") || codigo.startsWith("5");
                if (esError && (respuesta.getContent() == null || respuesta.getContent().isEmpty())) {
                    respuesta.setContent(new Content().addMediaType("application/json", new MediaType()
                            .schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))));
                }
            });
            return operacion;
        };
    }

    /** Registra el schema de ErrorResponse y ordena los grupos. */
    @Bean
    public OpenApiCustomizer esquemaDeErrorYOrdenDeTags() {
        return documento -> {
            ModelConverters.getInstance(true).read(ErrorResponse.class).forEach(documento.getComponents()::addSchemas);
            if (documento.getTags() != null) {
                List<Tag> tags = new ArrayList<>(documento.getTags());
                tags.sort(Comparator.comparingInt(OpenApiConfig::posicion).thenComparing(Tag::getName));
                documento.setTags(tags);
            }
        };
    }

    /** Público = marcado con @SecurityRequirements vacío, que deja la operación con la lista de seguridad vacía. */
    private static boolean esPublico(Operation operacion) {
        return operacion.getSecurity() != null && operacion.getSecurity().isEmpty();
    }

    private static boolean exigePermiso(HandlerMethod metodo) {
        PreAuthorize regla = metodo.getMethodAnnotation(PreAuthorize.class);
        if (regla == null) {
            regla = metodo.getBeanType().getAnnotation(PreAuthorize.class);
        }
        return regla != null && !"isAuthenticated()".equals(regla.value());
    }

    private static int posicion(Tag tag) {
        int i = ORDEN_TAGS.indexOf(tag.getName());
        return i < 0 ? ORDEN_TAGS.size() : i;
    }
}
