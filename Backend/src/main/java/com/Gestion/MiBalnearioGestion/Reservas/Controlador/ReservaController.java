package com.Gestion.MiBalnearioGestion.Reservas.Controlador;

import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoReservaService;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoReservaService;

import com.Gestion.MiBalnearioGestion.Reservas.DTO.CancelarReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CheckoutResponseDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ResolverRevisionDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaServicio;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reservas")
@RequiredArgsConstructor
@Tag(name = "Reserva Controller", description = "Endpoints para la gestión, consulta, checkout y cancelación de reservas")
public class ReservaController {

    private final IReservaServicio reservaServicio;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esElPropioCliente(#dto.clientePublicId)")

    @Operation(summary = "Crear una reserva inicial",
            description = "Registra una reserva pendiente sin generar un pago online. Solo para reservas que empiezan dentro de los próximos 2 días. Roles: ADMIN, GERENTE y ADMINISTRACION, o el propio cliente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Reserva creada con éxito"),
            @ApiResponse(responseCode = "400", description = "Datos de la reserva inválidos, o empieza después de los próximos 2 días", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el propio cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente o recurso no encontrado, o recurso sin tarifa para esas fechas", content = @Content),
            @ApiResponse(responseCode = "409", description = "Conflicto - Los recursos ya se encuentran reservados para las fechas seleccionadas", content = @Content)
    })
    public ResponseEntity<ReservaDTO> crearReservaInicial(@Valid @RequestBody ReservaDTO dto) {
        // Queda pendiente sin pago, igual que "pagar en el balneario": rige el mismo límite de anticipación
        reservaServicio.validarAnticipacionPagoEnBalneario(dto.getFechaInicio());
        ReservaEntity reserva = reservaServicio.crearReservaInicial(dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservaServicio.buscarPorPublicId(reserva.getPublicId()));
    }

    @PostMapping("/checkout-online")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esElPropioCliente(#dto.clientePublicId)")

    @Operation(summary = "Procesar checkout online de una reserva",
            description = "Registra una reserva PENDIENTE y genera el link de pago de Mercado Pago. El cliente tiene 15 minutos para pagar; si no, la reserva vence. Roles: ADMIN, GERENTE y ADMINISTRACION, o el propio cliente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Checkout e intención de pago generados con éxito"),
            @ApiResponse(responseCode = "400", description = "Datos de la reserva inválidos", content = @Content),
            @ApiResponse(responseCode = "401", description = "No autenticado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el propio cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente o recurso no encontrado, o recurso sin tarifa para esas fechas", content = @Content),
            @ApiResponse(responseCode = "409", description = "Conflicto - Los recursos ya se encuentran reservados para las fechas seleccionadas", content = @Content),
            @ApiResponse(responseCode = "502", description = "Mercado Pago no pudo generar el link de pago", content = @Content)
    })
    public ResponseEntity<CheckoutResponseDTO> checkoutOnline(@Valid @RequestBody ReservaDTO dto) {
        CheckoutResponseDTO respuesta = reservaServicio.crearReservaYGenerarCheckout(dto);
        return ResponseEntity.ok(respuesta);
    }



    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION', 'CARPERO') or @securityService.esDuenioDeLaReserva(#id)")
    @Operation(summary = "Obtener una reserva específica por ID",
            description = "Permite recuperar los datos de una reserva mediante su UUID público. Roles: ADMIN, GERENTE, ADMINISTRACION y CARPERO, o el dueño de la reserva.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Reserva encontrada y devuelta con éxito"),
            @ApiResponse(responseCode = "400", description = "La reserva no existe o el id tiene un formato inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - No tiene permisos sobre esta reserva", content = @Content)
    })
    public ResponseEntity<ReservaDTO> obtenerReservaEspecifica(
            @Parameter(description = "UUID público de la reserva a consultar", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012")
            @PathVariable UUID id) {
        return ResponseEntity.ok(reservaServicio.buscarPorPublicId(id));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION', 'CARPERO') or (#clientePublicId != null and @securityService.esElPropioCliente(#clientePublicId))")
    @Operation(summary = "Listar y filtrar reservas",
            description = "Obtiene una lista de reservas que pueden filtrarse de manera opcional por estado, rango de fechas y cliente. Roles: ADMIN, GERENTE, ADMINISTRACION y CARPERO. Un cliente solo lista las suyas, indicando su clientePublicId.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado de reservas obtenido con éxito"),
            @ApiResponse(responseCode = "400", description = "Filtro con formato inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE, ADMINISTRACION y CARPERO, o el propio cliente con su clientePublicId", content = @Content)
    })
    public ResponseEntity<List<ReservaDTO>> obtenerTodasLasReservas(
            @Parameter(description = "Filtrar por estado actual de la reserva")
            @RequestParam(required = false) EReservaEstado estado,

            @Parameter(description = "Filtrar reservas desde esta fecha de inicio (Formato ISO YYYY-MM-DD)", example = "2026-01-01")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,

            @Parameter(description = "Filtrar reservas hasta esta fecha de fin (Formato ISO YYYY-MM-DD)", example = "2026-12-31")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,

            @Parameter(description = "Filtrar por el UUID público del cliente asociado", example = "123e4567-e89b-12d3-a456-426614174000")
            @RequestParam(required = false) UUID clientePublicId) {
        return ResponseEntity.ok(reservaServicio.listarReservasConFiltros(estado, fechaDesde, fechaHasta, clientePublicId));
    }


    @PutMapping("/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esElPropioCliente(#dto.clientePublicId)")
    @Operation(summary = "Cancelar una reserva (Usuario/Cliente)",
            description = "Cancela en el momento una reserva sin pagar, hasta 48 horas antes de las 00:00 del día de inicio. Una reserva pagada no se cancela acá: el cliente lo pide en /reservas/{id}/solicitud-cancelacion. Roles: ADMIN, GERENTE y ADMINISTRACION, o el propio cliente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Reserva cancelada con éxito, no devuelve contenido", content = @Content),
            @ApiResponse(responseCode = "400", description = "Reserva pagada, faltan menos de 48 horas, no está pendiente ni confirmada, es de otro cliente o hay una cochera asociada sin confirmar", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el propio cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content)
    })
    public ResponseEntity<Void> cancelarReserva(@Valid @RequestBody CancelarReservaDTO dto) {
        reservaServicio.cancelarReservaConAnticipacion(dto);
        return ResponseEntity.noContent().build();
    }


    @PutMapping("/{id}/cancelar-administrativo")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Cancelar una reserva por la vía administrativa",
            description = "El personal cancela una reserva pendiente o confirmada sin el plazo de 48 horas. Si está cobrada, primero hay que anular el cobro. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Reserva cancelada por el área administrativa con éxito", content = @Content),
            @ApiResponse(responseCode = "400", description = "Reserva cobrada, no está pendiente ni confirmada, o hay una cochera asociada sin confirmar", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content)
    })
    public ResponseEntity<Void> cancelarReservaAdministrativa(
            @Parameter(description = "UUID público de la reserva a cancelar administrativamente", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012")
            @PathVariable UUID id,
            @Parameter(description = "Confirma que también se cancelen las cocheras que quedarían sin carpa o sombrilla")
            @RequestParam(defaultValue = "false") boolean cancelarCocherasAsociadas) {
            reservaServicio.cancelarReservaPorPersonal(id, cancelarCocherasAsociadas);
        return ResponseEntity.noContent().build();
    }

        @GetMapping("/{id}/cocheras-dependientes")
        @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esDuenioDeLaReserva(#id)")
        @Operation(summary = "Cocheras que quedarían sin carpa o sombrilla si se cancela esta reserva", description = "Sirve para avisar al usuario antes de cancelar: si la lista no está vacía, hay que pedir confirmación.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido (vacío si no hay ninguna)"),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el dueño de la reserva", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content)
    })
        public ResponseEntity<List<ReservaDTO>> cocherasDependientes(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id) {
        return ResponseEntity.ok(reservaServicio.listarCocherasDependientes(id));
         }


    @PostMapping("/sin-pago")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esElPropioCliente(#dto.clientePublicId)")
    @Operation(summary = "Reservar para pagar en el balneario",
            description = "Crea una reserva PENDIENTE que se paga al llegar. Solo para reservas que empiezan dentro de los próximos 2 días; "
                    + "vence al terminar el día de inicio si el cliente no se presentó a pagar. Roles: ADMIN, GERENTE y ADMINISTRACION, o el propio cliente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Reserva creada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, o empieza después de los próximos 2 días", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION, o el propio cliente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente o recurso no encontrado, o recurso sin tarifa para esas fechas", content = @Content),
            @ApiResponse(responseCode = "409", description = "Los recursos ya están reservados para esas fechas", content = @Content)
    })
    public ResponseEntity<ReservaDTO> reservarSinPago(@Valid @RequestBody ReservaDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservaServicio.reservarSinPago(dto));
    }

    @PutMapping("/{id}/confirmar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Confirmar una reserva pendiente", description = "Pasa a CONFIRMADA sin registrar un cobro y avisa al cliente por mail. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Reserva actualizada"),
            @ApiResponse(responseCode = "400", description = "La reserva no existe o no está pendiente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content)
    })
    public ResponseEntity<ReservaDTO> confirmar(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id) {
        return ResponseEntity.ok(reservaServicio.confirmarReserva(id));
    }

    @PutMapping("/{id}/revision/resolver")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Marcar como resuelto el aviso \"Requiere revisión\" de una reserva",
            description = "Quita la marca y registra en el historial quién lo resolvió y el motivo. No cancela ni devuelve nada. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Aviso resuelto"),
            @ApiResponse(responseCode = "400", description = "Motivo inválido o la reserva no tiene avisos para revisar", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Reserva no encontrada", content = @Content)
    })
    public ResponseEntity<ReservaDTO> resolverRevision(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id, @Valid @RequestBody ResolverRevisionDTO body) {
        return ResponseEntity.ok(reservaServicio.resolverRevision(id, body.motivo()));
    }

    @PutMapping("/{id}/rechazar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION')")
    @Operation(summary = "Rechazar una reserva pendiente", description = "Pasa a RECHAZADA, vence el link de pago si lo tenía y avisa al cliente por mail. Roles: ADMIN, GERENTE y ADMINISTRACION.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Reserva actualizada"),
            @ApiResponse(responseCode = "400", description = "La reserva no existe o no está pendiente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE y ADMINISTRACION", content = @Content)
    })
    public ResponseEntity<ReservaDTO> rechazar(@Parameter(description = "UUID público de la reserva", example = "d3b07384-d113-4c4e-9c8e-cfbd6c4e3012") @PathVariable UUID id) {
        return ResponseEntity.ok(reservaServicio.rechazarReserva(id));
    }
}
