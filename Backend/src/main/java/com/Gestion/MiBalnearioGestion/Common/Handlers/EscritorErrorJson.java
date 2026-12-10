package com.Gestion.MiBalnearioGestion.Common.Handlers;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Escribe un error con la misma forma que {@link ErrorResponse} (status, message, path, timestamp)
 * desde la capa de seguridad, que corre antes de los controladores y no pasa por GlobalExcepcionHandler.
 * Serializa con Jackson: la URI y el mensaje se escapan siempre (nada de armar el JSON a mano).
 * El mensaje tiene que ser genérico: nunca el de una excepción.
 */
public final class EscritorErrorJson {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private EscritorErrorJson() {
    }

    public static void escribir(HttpServletRequest request, HttpServletResponse response, int estado, String mensaje)
            throws IOException {
        ErrorResponse error = new ErrorResponse(estado, mensaje);
        error.setPath(request.getRequestURI());
        response.setStatus(estado);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(MAPPER.writeValueAsString(error));
        response.getWriter().flush();
    }
}
