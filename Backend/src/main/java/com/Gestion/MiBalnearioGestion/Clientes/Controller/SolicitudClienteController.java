package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.EEstadoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ETipoSolicitud;
import com.Gestion.MiBalnearioGestion.Clientes.Service.SolicitudClienteService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.RechazoSolicitudDTO;
import com.Gestion.MiBalnearioGestion.Clientes.dto.SolicitudClienteDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Solicitudes de clientes", description = "Revisión de las solicitudes de los clientes (hoy, reactivación de la cuenta)")
@RestController
@RequestMapping("/api/v1/clientes/solicitudes")
@RequiredArgsConstructor
public class SolicitudClienteController {

    private final SolicitudClienteService servicio;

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
    @Operation(summary = "Aprobar una solicitud", description = "Reactiva la cuenta y le avisa al cliente por mail. 409 si ya fue resuelta.")
    public ResponseEntity<SolicitudClienteDTO> aprobar(@PathVariable UUID id) {
        return ResponseEntity.ok(servicio.aprobar(id));
    }

    @PutMapping("/{id}/rechazar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Rechazar una solicitud", description = "Con motivo, que el cliente recibe por mail. 409 si ya fue resuelta.")
    public ResponseEntity<SolicitudClienteDTO> rechazar(@PathVariable UUID id, @Valid @RequestBody RechazoSolicitudDTO dto) {
        return ResponseEntity.ok(servicio.rechazar(id, dto.motivo()));
    }
}
