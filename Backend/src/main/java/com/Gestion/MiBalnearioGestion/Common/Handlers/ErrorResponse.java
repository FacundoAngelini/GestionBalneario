package com.Gestion.MiBalnearioGestion.Common.Handlers;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@Builder
@ToString
@Schema(description = "Formato de todos los errores de la API")
public class ErrorResponse {

    @Schema(description = "Código HTTP", example = "404")
    private int status;
    @Schema(description = "Mensaje para mostrar al usuario", example = "Pedido no encontrado")
    private String message;
    @Schema(description = "Ruta que se pidió", example = "/api/v1/pedidos/a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
    private String path;
    @Schema(description = "Fecha y hora del error", example = "2026-12-11T10:30:00")
    private LocalDateTime timestamp;

    /** Código para que el frontend distinga un caso puntual (por ejemplo, CUENTA_DADA_DE_BAJA). Sin código no sale. */
    @Schema(description = "Solo en casos puntuales: código para distinguirlos (por ejemplo, CUENTA_DADA_DE_BAJA)")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String codigo;

    /** Identificador de un error inesperado o de un conflicto de concurrencia: el mismo queda en el log del servidor junto con el detalle. En los demás no sale. */
    @Schema(description = "Solo en errores inesperados (500) y conflictos de concurrencia: identificador para buscarlo en el log del servidor")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String idError;

    public ErrorResponse(int status, String message) {
        this.status = status;
        this.message = message;
        this.timestamp = LocalDateTime.now();
    }
}