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

@Tag(name = "Solicitudes de clientes", description = "Revisión de las solicitudes de los clientes: reactivación de la cuenta, cambio de DNI y cancelación de una reserva pagada")
@RestController
@RequestMapping("/api/v1/clientes/solicitudes")
@RequiredArgsConstructor
public class SolicitudClienteController {

    private final SolicitudClienteService servicio;
    private final SolicitudCambioDniService cambioDniService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Listar solicitudes", description = "Filtros opcionales por estado y tipo. Lo más nuevo primero, hasta 200.")
    public ResponseEntity<List<SolicitudClienteDTO>> listar(
            @RequestParam(required = false) EEstadoSolicitud estado,
            @RequestParam(required = false) ETipoSolicitud tipo) {
        return ResponseEntity.ok(servicio.listar(estado, tipo));
    }

    @PutMapping("/{id}/aprobar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Aprobar una solicitud", description = "Reactiva la cuenta, cambia el DNI o cancela la reserva pagada (el cobro queda para devolver), y le avisa al cliente por mail. "
            + "Un cambio de DNI vuelve a validar el formato y que otro cliente no lo use (409), y borra las fotos. 409 si ya fue resuelta.")
    public ResponseEntity<SolicitudClienteDTO> aprobar(@PathVariable UUID id) {
        return ResponseEntity.ok(servicio.aprobar(id));
    }

    @PutMapping("/{id}/rechazar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Rechazar una solicitud", description = "Con motivo, que el cliente recibe por mail. Un cambio de DNI borra las fotos. 409 si ya fue resuelta.")
    public ResponseEntity<SolicitudClienteDTO> rechazar(@PathVariable UUID id, @Valid @RequestBody RechazoSolicitudDTO dto) {
        return ResponseEntity.ok(servicio.rechazar(id, dto.motivo()));
    }

    /**
     * Foto del DNI de un cambio pendiente (G.3). Son datos sensibles: no hay URL pública; el frontend la pide
     * con el JWT y arma una URL local de corta duración. No se guarda en ninguna caché.
     */
    @GetMapping("/{id}/fotos/{lado}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Ver una foto del DNI", description = "Frente o dorso de una solicitud de cambio de DNI pendiente. 404 si ya se resolvió (las fotos se borran).")
    public ResponseEntity<byte[]> foto(@PathVariable UUID id, @PathVariable ELadoDni lado) {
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
