package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.DevolucionClienteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoADevolverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** /pagos/** es permitAll en SecurityConfig: la protección es el @PreAuthorize de cada método. */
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
    public ResponseEntity<List<PagoADevolverDTO>> listar(
            @RequestParam(defaultValue = "PENDIENTE") EEstadoDevolucion estado) {
        return ResponseEntity.ok(servicio.listar(estado));
    }

    @GetMapping("/mios")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mis devoluciones",
            description = "Pagos a devolver de las reservas y pedidos del cliente logueado (se toma del token), pendientes y devueltos, el más nuevo primero. Sin datos internos.")
    public ResponseEntity<List<DevolucionClienteDTO>> mios() {
        return ResponseEntity.ok(servicio.listarDelCliente());
    }

    @PutMapping("/{publicId}/devolucion")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Registrar la devolución de un pago",
            description = "La devolución se hace a mano (panel de Mercado Pago o caja). Quién la registró se toma del usuario logueado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Devolución registrada; el pago pasa a DEVUELTO"),
            @ApiResponse(responseCode = "400", description = "Fecha futura o anterior al pago, monto inválido o mayor al del pago, motivo vacío"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN y GERENTE"),
            @ApiResponse(responseCode = "404", description = "Pago a devolver no encontrado"),
            @ApiResponse(responseCode = "409", description = "El pago ya figura como devuelto")
    })
    public ResponseEntity<PagoADevolverDTO> registrarDevolucion(
            @PathVariable UUID publicId,
            @Valid @RequestBody RegistrarDevolucionDTO body) {
        return ResponseEntity.ok(servicio.registrarDevolucion(publicId, body));
    }
}
