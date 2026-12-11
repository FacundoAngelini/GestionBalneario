package com.Gestion.MiBalnearioGestion.Clientes.Controller;

import com.Gestion.MiBalnearioGestion.Clientes.Service.ClienteGestionService;
import com.Gestion.MiBalnearioGestion.Clientes.dto.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Gestión de clientes", description = "Listado, ficha, alta, modificación, baja y reactivación de clientes por el personal. Roles: ADMIN, GERENTE y ADMINISTRACION")
@RestController
@RequestMapping("/api/v1/clientes/gestion")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
public class ClienteGestionController {

    private final ClienteGestionService servicio;

    @GetMapping
    @Operation(summary = "Listar clientes", description = "El texto busca en nombre, apellido, DNI, email y teléfono. Devuelve hasta 200 resultados. Sin 'activo' trae todos.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "400", description = "Filtro con formato inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content)
    })
    public ResponseEntity<List<ClienteResponse>> listar(
            @Parameter(description = "Texto a buscar en nombre, apellido, DNI, email y teléfono", example = "Pérez") @RequestParam(required = false) String texto, @Parameter(description = "true: activos; false: dados de baja; vacío: todos") @RequestParam(required = false) Boolean activo) {
        return ResponseEntity.ok(servicio.listar(texto, activo));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ficha de un cliente", description = "Datos, usuario, reservas activas y resumen de las anteriores.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Ficha obtenida"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado", content = @Content)
    })
    public ResponseEntity<ClienteFichaDTO> ficha(@Parameter(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID id) {
        return ResponseEntity.ok(servicio.ficha(id));
    }

    @PostMapping
    @Operation(summary = "Dar de alta a un cliente en el mostrador", description = "Con usuario y contraseña provisoria, que se le entrega al cliente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Cliente creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "409", description = "El usuario, el DNI, el email o el teléfono ya están registrados", content = @Content)
    })
    public ResponseEntity<ClienteFichaDTO> crear(@Valid @RequestBody ClienteAltaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(servicio.crear(dto));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar los datos de un cliente", description = "Incluye el DNI.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Datos modificados"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El DNI, el email o el teléfono ya son de otro cliente", content = @Content)
    })
    public ResponseEntity<ClienteFichaDTO> actualizar(@Parameter(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID id, @Valid @RequestBody ClienteEdicionDTO dto) {
        return ResponseEntity.ok(servicio.actualizar(id, dto));
    }

    @PutMapping("/{id}/estado")
    @Operation(summary = "Dar de baja o reactivar a un cliente",
            description = "Pide motivo. La baja se rechaza si el cliente tiene reservas pendientes o confirmadas.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Estado cambiado"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido (de 5 a 300 caracteres) o el cliente ya está en ese estado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "Baja rechazada: tiene reservas pendientes o confirmadas", content = @Content)
    })
    public ResponseEntity<ClienteFichaDTO> cambiarEstado(@Parameter(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID id, @Valid @RequestBody CambioEstadoClienteDTO dto) {
        return ResponseEntity.ok(servicio.cambiarEstado(id, dto));
    }

    @GetMapping("/{id}/historial")
    @Operation(summary = "Historial de la ficha de un cliente", description = "Altas, cambios de datos, bajas, reactivaciones y solicitudes, con quién los hizo.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente no encontrado", content = @Content)
    })
    public ResponseEntity<List<EventoClienteDTO>> historial(@Parameter(description = "UUID público del cliente", example = "1a2b3c4d-5e6f-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID id) {
        return ResponseEntity.ok(servicio.historial(id));
    }
}