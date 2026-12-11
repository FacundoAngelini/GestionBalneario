package com.Gestion.MiBalnearioGestion.Pagos.Controladores;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EFiltroEstadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoService;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago.PagoConsultaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


import java.time.LocalDate;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/pagos")
@RequiredArgsConstructor
@Tag(name = "Pago Controller", description = "Endpoints para el procesamiento de cobros presenciales, auditoría financiera y consultas transaccionales de caja")
public class PagoController {

    private final IPagoService pagoService;
    private final PagoConsultaService pagoConsultaService;

    @GetMapping("/pedido/{pedidoPublicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'CAJERO', 'MOZO') or @securityService.esDuenioDelPedido(#pedidoPublicId)")
    @Operation(summary = "Obtener pago por ID de pedido", description = "Recupera la información del pago imputado a una comanda específica. Permitido para staff interno o de forma dinámica para el CLIENTE dueño del pedido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Información del pago recuperada con éxito"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Restricción de seguridad por propiedad de recurso", content = @Content),
            @ApiResponse(responseCode = "404", description = "No se registró ningún pago para el pedido indicado", content = @Content)
    })
    public ResponseEntity<PagoDTO> obtenerPagoPorPedido(
            @Parameter(description = "UUID público del pedido asociado al pago", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pagoService.obtenerPagoPorPedido(pedidoPublicId));
    }

    @GetMapping("/{reservaPublicId}/pagos")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION') or @securityService.esDuenioDeLaReserva(#reservaPublicId)")
    @Operation(summary = "Obtener pago por ID de reserva", description = "Recupera el comprobante de pago vinculado al alquiler de un recurso (como carpas o sombrillas). Permitido para staff administrativo o el CLIENTE dueño de la reserva.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Información del pago de la reserva obtenida con éxito"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Privilegios insuficientes", content = @Content),
            @ApiResponse(responseCode = "404", description = "No se registran pagos para la reserva indicada", content = @Content)
    })
    public ResponseEntity<PagoReservaResponseDTO> obtenerPagoPorReserva(
            @Parameter(description = "UUID público de la reserva de alquiler", example = "7a8b9c0d-1e2f-3a4b-5c6d-e5f6d7c8b9a0")
            @PathVariable UUID reservaPublicId) {
        return ResponseEntity.ok(pagoService.obtenerPagoPorReserva(reservaPublicId));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION', 'CAJERO')")
    @Operation(summary = "Listar pagos con filtros, paginado (C.7)",
            description = "ADMIN y GERENTE ven todos; ADMINISTRACION solo los de reservas y CAJERO solo los de pedidos "
                    + "(pedir el otro tipo da 403). Orden: fecha de pago y alta, lo más nuevo primero. "
                    + "Estado A_DEVOLVER: tiene un pago a devolver pendiente; DEVUELTO: todos sus pagos a devolver se devolvieron.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Página de pagos"),
            @ApiResponse(responseCode = "400", description = "Rango de fechas o de montos inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Rol sin acceso o tipo de pago fuera de su alcance", content = @Content)
    })
    public ResponseEntity<PaginaDTO<PagoResumenDTO>> listarPagosFiltrados(
            @Parameter(description = "RESERVA o PEDIDO") @RequestParam(required = false) ETipoPago tipo,
            @Parameter(description = "Estado del pago o de su devolución") @RequestParam(required = false) EFiltroEstadoPago estado,
            @Parameter(description = "Filtrar por canal o medio de cobro") @RequestParam(required = false) MetodoPago metodo,
            @Parameter(description = "Monto mínimo", example = "5000.0") @RequestParam(required = false) Double montoMin,
            @Parameter(description = "Monto máximo", example = "75000.50") @RequestParam(required = false) Double montoMax,
            @Parameter(description = "Fecha de pago desde (YYYY-MM-DD)", example = "2026-01-01") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
            @Parameter(description = "Fecha de pago hasta (YYYY-MM-DD)", example = "2026-06-16") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
            @Parameter(description = "Número de página, desde 0") @RequestParam(required = false) Integer pagina,
            @Parameter(description = "Tamaño de página: 20 por omisión, 100 como máximo") @RequestParam(required = false) Integer tamanio) {
        return ResponseEntity.ok(pagoConsultaService.listar(
                tipo, estado, metodo, montoMin, montoMax, fechaDesde, fechaHasta, pagina, tamanio));
    }

    @GetMapping("/cierre")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'CAJERO')")
    @Operation(summary = "Cierre del día",
            description = "Cobros de pedidos de un día: total por medio de pago (efectivo, posnet y online) y lo que cobró cada empleado. "
                    + "Los anulados van aparte y no suman. No incluye reservas. Sin fecha, el día de hoy.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cierre del día"),
            @ApiResponse(responseCode = "403", description = "Rol sin acceso", content = @Content)
    })
    public ResponseEntity<CierreDiaDTO> cierreDelDia(
            @Parameter(description = "Día (YYYY-MM-DD)", example = "2026-12-10") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(pagoConsultaService.cierreDelDia(fecha));
    }

    @GetMapping("/{publicId}/detalle")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'ADMINISTRACION', 'CAJERO')")
    @Operation(summary = "Detalle de un pago (C.7)",
            description = "El pago, su reserva o su pedido y sus pagos a devolver. Mismo alcance por rol que el listado; "
                    + "el email del cliente solo para ADMIN y GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Detalle del pago"),
            @ApiResponse(responseCode = "403", description = "Rol sin acceso o pago fuera de su alcance", content = @Content),
            @ApiResponse(responseCode = "404", description = "El pago no existe", content = @Content)
    })
    public ResponseEntity<PagoDetalleDTO> detalle(@PathVariable UUID publicId) {
        return ResponseEntity.ok(pagoConsultaService.detalle(publicId));
    }
}
