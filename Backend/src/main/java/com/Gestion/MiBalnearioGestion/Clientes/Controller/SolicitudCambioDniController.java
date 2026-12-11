package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudCambioDniService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudCambioDniDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;

/** El cliente pide el cambio de su DNI y consulta cómo quedó (G.3). El cliente sale siempre del token. */
@Tag(name = "Cambio de DNI", description = "Solicitud del cliente para cambiar su DNI, con fotos del frente y del dorso")
@RestController
@RequestMapping("/api/v1/clientes/me/solicitudes/cambio-dni")
@RequiredArgsConstructor
public class SolicitudCambioDniController {

    private final SolicitudCambioDniService servicio;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Pedir el cambio de DNI",
            description = "Número nuevo (7 u 8 dígitos), fotos del frente y del dorso (JPG, PNG o WEBP de hasta 5 MB cada una) "
                    + "y comentario opcional. 409 si ya hay una pendiente o si el DNI lo usa otra cuenta. Solo CLIENTE.",
            // springdoc pondría los textos en la URL: van en el formulario, junto con la imagen
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @Content(
                    mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(types = "object", requiredProperties = {"dni", "frente", "dorso"}),
                    schemaProperties = {
                            @SchemaProperty(name = "dni", schema = @Schema(types = "integer", format = "int32", description = "DNI nuevo, 7 u 8 dígitos", example = "30111222")),
                            @SchemaProperty(name = "comentario", schema = @Schema(types = "string", maxLength = 300, description = "Comentario opcional, hasta 300 caracteres")),
                            @SchemaProperty(name = "frente", schema = @Schema(types = "string", format = "binary", description = "Foto del frente: JPG, PNG o WEBP de hasta 5 MB")),
                            @SchemaProperty(name = "dorso", schema = @Schema(types = "string", format = "binary", description = "Foto del dorso: JPG, PNG o WEBP de hasta 5 MB"))
                    })))
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud registrada"),
            @ApiResponse(responseCode = "400", description = "Falta el DNI o una foto, DNI sin 7 u 8 dígitos, archivo que no es JPG, PNG o WEBP, o comentario de más de 300 caracteres", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo CLIENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "La cuenta no tiene una ficha de cliente", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya hay una solicitud pendiente o el DNI lo usa otra cuenta", content = @Content),
            @ApiResponse(responseCode = "413", description = "Una foto supera los 5 MB", content = @Content),
            @ApiResponse(responseCode = "422", description = "Es el DNI actual de la cuenta, o la cuenta está dada de baja", content = @Content)
    })
    public ResponseEntity<SolicitudCambioDniDTO> solicitar(
            @Parameter(hidden = true) Principal principal,
            // Opcionales acá para que el servicio responda 400 con un mensaje claro y no un error genérico
            @Parameter(hidden = true) @RequestParam(value = "dni", required = false) Integer dni,
            @Parameter(hidden = true) @RequestParam(value = "comentario", required = false) String comentario,
            @RequestPart(value = "frente", required = false) MultipartFile frente,
            @RequestPart(value = "dorso", required = false) MultipartFile dorso) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(servicio.solicitar(principal.getName(), dni, comentario, frente, dorso));
    }

    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mi última solicitud de cambio de DNI", description = "204 si nunca pidió uno. Sin fotos. Solo CLIENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Última solicitud"),
            @ApiResponse(responseCode = "204", description = "Nunca pidió un cambio de DNI", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo CLIENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "La cuenta no tiene una ficha de cliente", content = @Content)
    })
    public ResponseEntity<SolicitudCambioDniDTO> ultima(@Parameter(hidden = true) Principal principal) {
        return servicio.ultima(principal.getName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
