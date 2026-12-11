package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.DevolucionClienteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoADevolverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Exige sesión como toda la API; el rol lo define el @PreAuthorize de cada método. */
@Tag(name = "Pagos a devolver", description = "Pagos que hay que devolver a mano y registro de la devolución (C.6)")
@RestController
@RequestMapping("/api/v1/pagos/a-devolver")
@RequiredArgsConstructor
public class PagoADevolverController {

    private final PagoADevolverService servicio;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Listar pagos a devolver",
            description = "PENDIENTE (por omisión, del más viejo al más nuevo) o DEVUELTO (la devolución más reciente primero).")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido (vacío si no hay ninguno)"),
            @ApiResponse(responseCode = "400", description = "Estado inexistente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content)
    })
    public ResponseEntity<List<PagoADevolverDTO>> listar(
            @Parameter(description = "PENDIENTE o DEVUELTO") @RequestParam(defaultValue = "PENDIENTE") EEstadoDevolucion estado) {
        return ResponseEntity.ok(servicio.listar(estado));
    }

    @GetMapping("/mios")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mis devoluciones",
            description = "Pagos a devolver de las reservas y pedidos del cliente logueado (se toma del token), pendientes y devueltos, el más nuevo primero. Sin datos internos.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido (vacío si no tiene devoluciones)"),
            @ApiResponse(responseCode = "403", description = "Solo CLIENTE", content = @Content)
    })
    public ResponseEntity<List<DevolucionClienteDTO>> mios() {
        return ResponseEntity.ok(servicio.listarDelCliente());
    }

    @PutMapping("/{publicId}/devolucion")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Registrar la devolución de un pago",
            description = "La devolución se hace a mano (panel de Mercado Pago o caja). Quién la registró se toma del usuario logueado. Solo ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Devolución registrada; el pago pasa a DEVUELTO"),
            @ApiResponse(responseCode = "400", description = "Fecha futura o anterior al pago, monto inválido o mayor al del pago, motivo vacío", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pago a devolver no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El pago ya figura como devuelto", content = @Content)
    })
    public ResponseEntity<PagoADevolverDTO> registrarDevolucion(
            @Parameter(description = "UUID público del pago a devolver", example = "5f4e3d2c-b1a0-4e8d-8c6b-5a4f3e2d1c0b") @PathVariable UUID publicId,
            @Valid @RequestBody RegistrarDevolucionDTO body) {
        return ResponseEntity.ok(servicio.registrarDevolucion(publicId, body));
    }
}
