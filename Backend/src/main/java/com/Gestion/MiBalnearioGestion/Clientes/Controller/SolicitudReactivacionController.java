package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudClienteService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.MensajeDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudReactivacionDTO;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Pedido público de reactivación de una cuenta de cliente dada de baja (G.2). */
@Tag(name = "Auth Controller")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class SolicitudReactivacionController {

    static final String MENSAJE_SOLICITUD_ENVIADA =
            "Recibimos tu solicitud. Te vamos a avisar por mail cuando la revisen.";

    private final SolicitudClienteService servicio;
    private final LimitadorSolicitudes limitador;

    @PostMapping("/reactivacion")
    @PreAuthorize("permitAll()")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Solicitar la reactivación de una cuenta dada de baja",
            description = "Exige usuario y contraseña. Con credenciales incorrectas o usuario inexistente responde lo mismo que el login.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud registrada"),
            @ApiResponse(responseCode = "400", description = "Usuario o contraseña vacíos, o comentario de más de 300 caracteres", content = @Content),
            @ApiResponse(responseCode = "401", description = "Usuario o contraseña incorrecta", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya tiene una solicitud pendiente", content = @Content),
            @ApiResponse(responseCode = "422", description = "Cuenta activa, de empleado, o límite de rechazos alcanzado", content = @Content),
            @ApiResponse(responseCode = "429", description = "Demasiadas solicitudes desde la misma IP o para el mismo usuario", content = @Content)
    })
    public ResponseEntity<MensajeDTO> solicitar(@Valid @RequestBody SolicitudReactivacionDTO dto, HttpServletRequest http) {
        limitador.verificarReactivacion(http.getRemoteAddr(), dto.nombreUsuario());
        servicio.solicitarReactivacion(dto.nombreUsuario(), dto.contrasenia(), dto.comentario());
        return ResponseEntity.status(HttpStatus.CREATED).body(new MensajeDTO(MENSAJE_SOLICITUD_ENVIADA));
    }
}
