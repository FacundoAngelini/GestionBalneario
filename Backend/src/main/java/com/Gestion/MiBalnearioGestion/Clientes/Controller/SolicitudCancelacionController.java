package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudCancelacionService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.PedidoCancelacionDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.SolicitudCancelacionDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

/** El cliente pide cancelar una reserva pagada (ADR 0017). El usuario sale siempre del token. */
@Tag(name = "Cancelación de reservas pagadas", description = "Solicitud del cliente para cancelar una reserva ya pagada")
@RestController
@RequestMapping("/api/v1/reservas/{id}/solicitud-cancelacion")
@RequiredArgsConstructor
public class SolicitudCancelacionController {

    private final SolicitudCancelacionService servicio;

    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Pedir la cancelación de una reserva pagada",
            description = "Hasta 48 horas antes de las 00:00 del día de inicio. La reserva sigue vigente hasta que el personal la apruebe. Solo CLIENTE, sobre sus propias reservas.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud registrada"),
            @ApiResponse(responseCode = "400", description = "Comentario de más de 300 caracteres o id con formato inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo CLIENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "La reserva no existe o es de otro cliente", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya hay una solicitud pendiente", content = @Content),
            @ApiResponse(responseCode = "422", description = "Sin pagar, fuera de plazo, ya revisada o con una cochera sin confirmar", content = @Content)
    })
    public ResponseEntity<SolicitudCancelacionDTO> solicitar(@Parameter(hidden = true) Principal principal,
                                                             @Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id,
                                                             @Valid @RequestBody PedidoCancelacionDTO pedido) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.solicitar(principal.getName(), id, pedido));
    }
}
