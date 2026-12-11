package com.Gestion.MiBalnearioGestion.Common.Handlers;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@Builder
@ToString
public class ErrorResponse {

    private int status;
    private String message;
    private String path;
    private LocalDateTime timestamp;

    /** Código para que el frontend distinga un caso puntual (por ejemplo, CUENTA_DADA_DE_BAJA). Sin código no sale. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String codigo;

    /** Identificador de un error inesperado o de un conflicto de concurrencia: el mismo queda en el log del servidor junto con el detalle. En los demás no sale. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String idError;

    public ErrorResponse(int status, String message) {
        this.status = status;
        this.message = message;
        this.timestamp = LocalDateTime.now();
    }
}