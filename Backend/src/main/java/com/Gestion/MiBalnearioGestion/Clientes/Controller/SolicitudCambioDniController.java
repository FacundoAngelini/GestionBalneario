package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudCambioDniService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudCambioDniDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
                    + "y comentario opcional. 409 si ya hay una pendiente o si el DNI lo usa otra cuenta.")
    public ResponseEntity<SolicitudCambioDniDTO> solicitar(
            @Parameter(hidden = true) Principal principal,
            // Opcionales acá para que el servicio responda 400 con un mensaje claro y no un error genérico
            @RequestParam(value = "dni", required = false) Integer dni,
            @RequestParam(value = "comentario", required = false) String comentario,
            @RequestPart(value = "frente", required = false) MultipartFile frente,
            @RequestPart(value = "dorso", required = false) MultipartFile dorso) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(servicio.solicitar(principal.getName(), dni, comentario, frente, dorso));
    }

    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mi última solicitud de cambio de DNI", description = "204 si nunca pidió uno. Sin fotos.")
    public ResponseEntity<SolicitudCambioDniDTO> ultima(@Parameter(hidden = true) Principal principal) {
        return servicio.ultima(principal.getName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
