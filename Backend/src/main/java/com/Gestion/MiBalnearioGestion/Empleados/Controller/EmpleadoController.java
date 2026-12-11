package com.Gestion.MiBalnearioGestion.Empleados.Controller;

import com.Gestion.MiBalnearioGestion.Empleados.DTO.*;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Empleados.Servicio.IEmpleadoService;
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

@RestController
@RequestMapping("/api/v1/empleados")
@RequiredArgsConstructor
@Tag(name = "Empleado Controller", description = "Alta, consulta, modificación y cambios de estado de empleados")
public class EmpleadoController {

    private static final String GESTION = "hasAnyRole('ADMIN', 'GERENTE')";

    private final IEmpleadoService empleadoService;

    @GetMapping
    @PreAuthorize(GESTION)
    @Operation(summary = "Listar empleados", description = "Sin filtro trae todos los estados. El gerente no ve a los administradores. Roles: ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "400", description = "Estado inexistente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content)
    })
    public ResponseEntity<List<EmpleadoFichaDTO>> listar(@Parameter(description = "Filtrar por estado del empleado") @RequestParam(required = false) EEstadoEmpleado estado) {
        return ResponseEntity.ok(empleadoService.listarEmpleados(estado));
    }

    @GetMapping("/{id}")
    @PreAuthorize(GESTION + " or @securityService.esElPropioEmpleado(#id)")
    @Operation(summary = "Ficha de un empleado", description = "El propio empleado ve su ficha sin el sueldo. Roles: ADMIN y GERENTE, o el propio empleado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Ficha obtenida"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE, o el propio empleado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Empleado no encontrado", content = @Content)
    })
    public ResponseEntity<EmpleadoFichaDTO> buscarPorId(@Parameter(description = "UUID público del empleado", example = "3b2c1d0a-4e5f-6a7b-8c9d-0e1f2a3b4c5d") @PathVariable UUID id) {
        return ResponseEntity.ok(empleadoService.buscarPorIDpublico(id));
    }

    @PostMapping
    @PreAuthorize(GESTION)
    @Operation(summary = "Dar de alta a un empleado", description = "El administrador crea cualquier rol; el gerente, solo los de menor rango. Roles: ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Empleado creado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o rol inexistente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "El sector no existe", content = @Content),
            @ApiResponse(responseCode = "409", description = "El usuario, el DNI, el email o el CUIT ya están registrados", content = @Content),
            @ApiResponse(responseCode = "422", description = "No puede crear un empleado con ese rol", content = @Content)
    })
    public ResponseEntity<EmpleadoFichaDTO> crear(@Valid @RequestBody EmpleadoDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(empleadoService.crearEmpleado(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize(GESTION)
    @Operation(summary = "Modificar los datos de un empleado", description = "Solo de rango inferior. El rol no se cambia. Roles: ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Datos modificados"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "Empleado o sector no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El DNI, el email o el CUIT ya son de otro empleado", content = @Content),
            @ApiResponse(responseCode = "422", description = "No puede modificar a ese empleado por su rango", content = @Content)
    })
    public ResponseEntity<EmpleadoFichaDTO> actualizar(@Parameter(description = "UUID público del empleado", example = "3b2c1d0a-4e5f-6a7b-8c9d-0e1f2a3b4c5d") @PathVariable UUID id, @Valid @RequestBody EmpleadoUpdateDTO dto) {
        return ResponseEntity.ok(empleadoService.actualizarEmpleado(id, dto));
    }

    @PutMapping("/{id}/estado")
    @PreAuthorize(GESTION)
    @Operation(summary = "Cambiar el estado de un empleado",
            description = "Suspender, dar licencia, dar de baja y reactivar piden motivo (5 a 300 caracteres). Solo la baja bloquea el ingreso. Roles: ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Estado cambiado"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido, mismo estado o cambio no permitido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "Empleado no encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "No puede modificar a ese empleado por su rango", content = @Content)
    })
    public ResponseEntity<EmpleadoFichaDTO> cambiarEstado(@Parameter(description = "UUID público del empleado", example = "3b2c1d0a-4e5f-6a7b-8c9d-0e1f2a3b4c5d") @PathVariable UUID id, @Valid @RequestBody CambioEstadoEmpleadoDTO dto) {
        return ResponseEntity.ok(empleadoService.cambiarEstado(id, dto));
    }

    @GetMapping("/{id}/historial")
    @PreAuthorize(GESTION + " or @securityService.esElPropioEmpleado(#id)")
    @Operation(summary = "Historial de la ficha de un empleado", description = "Alta, cambios de datos y de estado. Roles: ADMIN y GERENTE, o el propio empleado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE, o el propio empleado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Empleado no encontrado", content = @Content)
    })
    public ResponseEntity<List<EventoEmpleadoDTO>> historial(@Parameter(description = "UUID público del empleado", example = "3b2c1d0a-4e5f-6a7b-8c9d-0e1f2a3b4c5d") @PathVariable UUID id) {
        return ResponseEntity.ok(empleadoService.historial(id));
    }

    @PatchMapping("/me")
    @PreAuthorize("isAuthenticated() and !hasRole('RESTRINGIDO')")
    @Operation(summary = "El empleado modifica su email y su teléfono",
            description = "No disponible si la cuenta está suspendida, de vacaciones o de licencia.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Datos modificados"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Cuenta con acceso restringido", content = @Content),
            @ApiResponse(responseCode = "404", description = "La cuenta no tiene una ficha de empleado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El email ya es de otro empleado", content = @Content)
    })
    public ResponseEntity<EmpleadoResponseDTO> actualizarMiFicha(
            java.security.Principal principal, @Valid @RequestBody EmpleadoPerfilUpdateDTO dto) {
        return ResponseEntity.ok(empleadoService.actualizarMiFicha(principal.getName(), dto));
    }
}