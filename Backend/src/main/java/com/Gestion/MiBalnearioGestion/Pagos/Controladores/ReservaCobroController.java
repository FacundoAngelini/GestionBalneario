package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IReservaCobroServicio;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.EventoReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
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

@Tag(name = "Cobros de reservas", description = "Registro y anulación de cobros, comprobante, historial y reserva presencial")
@RestController
@RequestMapping("/api/v1/reservas")
@RequiredArgsConstructor
public class ReservaCobroController {

    private static final String PERSONAL = "hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')";

    private final IReservaCobroServicio cobroServicio;
    private final ReservaAuditoriaServicio auditoria;

    @PostMapping("/presencial")
    @PreAuthorize(PERSONAL)
    @Operation(summary = "Crear una reserva en el mostrador", description = "Crea la reserva a nombre de un cliente ya registrado. Con cobrarAhora=true registra además el cobro en EFECTIVO (con el descuento configurado), TARJETA o MERCADO_PAGO (posnet); sin medio indicado, EFECTIVO. TRANSFERENCIA no se acepta. Sin cobrar, queda confirmada y con el cobro pendiente. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Reserva creada; el comprobante es null si no se cobró"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o medio de pago no permitido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente o recurso no encontrado, o recurso sin tarifa para esas fechas", content = @Content),
            @ApiResponse(responseCode = "409", description = "Los recursos ya están reservados para esas fechas", content = @Content)
    })
    public ResponseEntity<ReservaPresencialResponseDTO> crearPresencial(@Valid @RequestBody ReservaPresencialDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cobroServicio.crearPresencial(dto));
    }

    @PostMapping("/{id}/cobro")
    @PreAuthorize(PERSONAL)
    @Operation(summary = "Registrar el cobro de una reserva", description = "Quien cobra se toma del usuario logueado. Si la reserva estaba pendiente, queda confirmada. Acepta EFECTIVO (con el descuento configurado), TARJETA o MERCADO_PAGO (posnet); sin cuerpo, EFECTIVO. TRANSFERENCIA no se acepta. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cobro registrado; devuelve el comprobante"),
            @ApiResponse(responseCode = "400", description = "Medio de pago no permitido, reserva ya cobrada o en un estado que no se cobra", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Tiene un pago en proceso en Mercado Pago", content = @Content)
    })
    public ResponseEntity<CobroComprobanteDTO> registrarCobro(
            @Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id,
            @RequestBody(required = false) CobroRequestDTO body) {
        MetodoPago metodo = body == null || body.metodoPago() == null ? MetodoPago.EFECTIVO : body.metodoPago();
        return ResponseEntity.ok(cobroServicio.registrarCobro(id, metodo));
    }

    @GetMapping("/{id}/cobro")
    @PreAuthorize(PERSONAL + " or @securityService.esDuenioDeLaReserva(#id)")
    @Operation(summary = "Obtener el comprobante del cobro vigente de una reserva", description = "Roles: ADMIN, GERENTE y ADMINISTRACION, o el dueño de la reserva.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comprobante obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el dueño de la reserva", content = @Content),
            @ApiResponse(responseCode = "404", description = "La reserva no existe o no tiene un cobro vigente", content = @Content)
    })
    public ResponseEntity<CobroComprobanteDTO> comprobante(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id) {
        return ResponseEntity.ok(cobroServicio.obtenerComprobante(id));
    }

    @PutMapping("/{id}/cobro/anular")
    @PreAuthorize(PERSONAL)
    @Operation(summary = "Anular el cobro de una reserva", description = "El motivo es obligatorio y queda registrado junto con quién lo anuló. "
            + "Con devolverDinero=true el cobro queda en pagos a devolver. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cobro anulado; devuelve la reserva"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido o reserva sin un cobro vigente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content)
    })
    public ResponseEntity<ReservaDTO> anularCobro(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id, @Valid @RequestBody AnularCobroDTO body) {
        return ResponseEntity.ok(cobroServicio.anularCobro(id, body.motivo(), body.conDevolucion()));
    }

    @GetMapping("/{id}/historial")
    @PreAuthorize(PERSONAL)
    @Operation(summary = "Historial de acciones de una reserva", description = "Del más viejo al más nuevo. Si la reserva no existe, devuelve una lista vacía. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content)
    })
    public ResponseEntity<List<EventoReservaDTO>> historial(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id) {
        return ResponseEntity.ok(auditoria.historial(id));
    }
}