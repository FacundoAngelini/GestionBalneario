package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ELadoDni;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudCambioDniService;
import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudClienteService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.FotoDniDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.RechazoSolicitudDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudClienteDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Solicitudes de clientes", description = "Revisión de las solicitudes de los clientes: reactivación de la cuenta, cambio de DNI y cancelación de una reserva pagada. Roles: ADMIN, GERENTE y ADMINISTRACION")
@RestController
@RequestMapping("/api/v1/clientes/solicitudes")
@RequiredArgsConstructor
public class SolicitudClienteController {

    private final SolicitudClienteService servicio;
    private final SolicitudCambioDniService cambioDniService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Listar solicitudes", description = "Filtros opcionales por estado y tipo. Lo más nuevo primero, hasta 200.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "400", description = "Estado o tipo inexistente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content)
    })
    public ResponseEntity<List<SolicitudClienteDTO>> listar(
            @Parameter(description = "Filtrar por estado") @RequestParam(required = false) EEstadoSolicitud estado,
            @Parameter(description = "Filtrar por tipo de solicitud") @RequestParam(required = false) ETipoSolicitud tipo) {
        return ResponseEntity.ok(servicio.listar(estado, tipo));
    }

    @PutMapping("/{id}/aprobar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Aprobar una solicitud", description = "Reactiva la cuenta, cambia el DNI o cancela la reserva pagada (el cobro queda para devolver), y le avisa al cliente por mail. "
            + "Un cambio de DNI vuelve a validar el formato y que otro cliente no lo use (409), y borra las fotos. 409 si ya fue resuelta.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud aprobada"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Solicitud no encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya fue resuelta, o la cuenta, el DNI o la reserva cambiaron y no se puede aprobar", content = @Content)
    })
    public ResponseEntity<SolicitudClienteDTO> aprobar(@Parameter(description = "UUID público de la solicitud", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7") @PathVariable UUID id) {
        return ResponseEntity.ok(servicio.aprobar(id));
    }

    @PutMapping("/{id}/rechazar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Rechazar una solicitud", description = "Con motivo, que el cliente recibe por mail. Un cambio de DNI borra las fotos. 409 si ya fue resuelta.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud rechazada"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido (de 5 a 300 caracteres)", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Solicitud no encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya fue resuelta", content = @Content)
    })
    public ResponseEntity<SolicitudClienteDTO> rechazar(@Parameter(description = "UUID público de la solicitud", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7") @PathVariable UUID id, @Valid @RequestBody RechazoSolicitudDTO dto) {
        return ResponseEntity.ok(servicio.rechazar(id, dto.motivo()));
    }

    /**
     * Foto del DNI de un cambio pendiente (G.3). Son datos sensibles: no hay URL pública; el frontend la pide
     * con el JWT y arma una URL local de corta duración. No se guarda en ninguna caché.
     */
    @GetMapping("/{id}/fotos/{lado}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Ver una foto del DNI", description = "Frente o dorso de una solicitud de cambio de DNI pendiente. 404 si ya se resolvió (las fotos se borran).")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "La imagen, en el formato en que se subió", content = {
                    @Content(mediaType = "image/jpeg", schema = @Schema(type = "string", format = "binary")),
                    @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
                    @Content(mediaType = "image/webp", schema = @Schema(type = "string", format = "binary"))
            }),
            @ApiResponse(responseCode = "400", description = "Lado inexistente o id con formato inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Solicitud o foto no encontrada, o solicitud ya resuelta", content = @Content)
    })
    public ResponseEntity<byte[]> foto(@Parameter(description = "UUID público de la solicitud", example = "7c9e6679-7425-40de-944b-e07fc1f90ae7") @PathVariable UUID id, @Parameter(description = "Lado del DNI") @PathVariable ELadoDni lado) {
        FotoDniDTO foto = cambioDniService.foto(id, lado);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.tipoContenido()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(foto.contenido());
    }
}
