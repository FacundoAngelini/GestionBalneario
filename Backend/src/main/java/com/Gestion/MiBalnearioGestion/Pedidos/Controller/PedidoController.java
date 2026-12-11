package com.Gestion.MiBalnearioGestion.Pedidos.Controller;

import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.*;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.DetallePedidoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IPedidoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.PedidoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
@RestController
@RequestMapping("/api/v1/pedidos")
@RequiredArgsConstructor
@Tag(name = "Pedido Controller", description = "Endpoints para la gestión del ciclo de vida de los pedidos, comanda gastronómica y lógica de cobranza/cancelación")
public class PedidoController {

    private final IPedidoService pedidoService;
    private final IDetallePedidoService detallePedidoService;

    @PostMapping("/mesa")
    @PreAuthorize("hasAnyRole('MOZO', 'CAJERO', 'GERENTE', 'ADMIN')")
    @Operation(summary = "Crear pedido para una mesa", description = "Registra una comanda vinculada a una mesa física del salón gastronómico. Roles: MOZO, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido de mesa creado con éxito"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos o producto agotado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, CAJERO, GERENTE y ADMIN", content = @Content),
            @ApiResponse(responseCode = "404", description = "Mesa o producto no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "La mesa ya tiene una cuenta abierta", content = @Content)
    })
    public ResponseEntity<PedidoResponse> crearPedidoMesa(@Valid @RequestBody PedidoLugarDTO dto) {
        return ResponseEntity.ok(pedidoService.crearPedidoMesa(dto));
    }

    @PostMapping("/mesa/{mesaPublicId}/cuenta")
    @PreAuthorize("hasAnyRole('MOZO', 'CAJERO', 'GERENTE', 'ADMIN')")
    @Operation(summary = "Abrir una cuenta vacía para una mesa", description = "La mesa queda ocupada y sin productos. Roles: MOZO, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Cuenta abierta"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, CAJERO, GERENTE y ADMIN", content = @Content),
            @ApiResponse(responseCode = "404", description = "Mesa no encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "La mesa ya tiene una cuenta abierta", content = @Content)
    })
    public ResponseEntity<PedidoResponse> abrirCuentaMesa(@Parameter(description = "UUID público de la mesa", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID mesaPublicId) {
        return ResponseEntity.status(201).body(pedidoService.abrirCuentaMesa(mesaPublicId));
    }

    @PostMapping("/lugar/online")
    // El cliente solo pide a su nombre (F.6-B); admin y gerente pueden cargarlo para un cliente
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE') or (hasRole('CLIENTE') and #dto.clienteId != null and @securityService.esElPropioCliente(#dto.clienteId))")
    @Operation(summary = "Crear pedido online desde un recurso",
            description = "El cliente pide a la carpa o sombrilla que tiene reservada: hace falta una reserva CONFIRMADA de ese recurso que incluya el día de hoy. "
                    + "El clienteId tiene que ser el del token (admin y gerente pueden indicar otro). Queda PENDIENTE_PAGO con linkPago de Mercado Pago por 10 minutos.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido online registrado con éxito (Listo para pasarela de pago)"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente o clienteId ajeno", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente, carpa, sombrilla o producto no encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "El cliente no tiene una reserva confirmada de ese recurso para hoy", content = @Content),
            @ApiResponse(responseCode = "502", description = "Mercado Pago no pudo generar el link de pago", content = @Content)
    })
    public ResponseEntity<PedidoResponse> crearPedidoLugarOnline(@Valid @RequestBody PedidoLugarDTO dto) {
        return ResponseEntity.ok(pedidoService.crearPedidoLugarOnline(dto));
    }

    @PostMapping("/lugar/presencial")
    @PreAuthorize("hasAnyRole('CAJERO', 'GERENTE', 'ADMIN')")
    @Operation(summary = "Pedido para llevar a una carpa o sombrilla",
            description = "Pedido cargado en el mostrador para llevar a una carpa o sombrilla. Lo cargan cajero, gerente o admin (el repartidor no). El empleado que lo carga sale del token. "
                    + "Paga ahora: metodoPago EFECTIVO (con el descuento configurado) o MERCADO_PAGO (posnet); queda CONFIRMADO, entra a cocina y devuelve el ticket. "
                    + "Paga al entregar (pagaAlEntregar = true, sin metodoPago): queda PENDIENTE_PAGO, entra a cocina igual, no vence y lo cobra el repartidor con cobrar-efectivo o cobrar-posnet antes de marcarlo entregado; ticket null.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido creado. Devuelve el pedido y, si pagó, el ticket."),
            @ApiResponse(responseCode = "400", description = "Sin productos, medio de pago inválido o medio de pago en un pedido que paga al entregar", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Carpa, sombrilla o producto no encontrado", content = @Content)
    })
    public ResponseEntity<PedidoPresencialResponse> crearPedidoLugarPresencial(@Valid @RequestBody PedidoLugarDTO dto) {
        return ResponseEntity.ok(pedidoService.crearPedidoLugarPresencial(dto));
    }

    @GetMapping("/mios")
    @PreAuthorize("hasRole('CLIENTE')")
    @Operation(summary = "Mis pedidos",
            description = "Pedidos del cliente logueado (sale del token), del más nuevo al más viejo, con estado de pago y de cocina. "
                    + "Un pedido online sin pagar trae vencimientoPago y, mientras no venció, el linkPago para retomar el pago.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido (vacío si no tiene pedidos)"),
            @ApiResponse(responseCode = "403", description = "Solo CLIENTE", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> misPedidos() {
        return ResponseEntity.ok(pedidoService.listarDelCliente());
    }

    @GetMapping("/{publicId}")
    @PreAuthorize("hasAnyRole('ADMIN','GERENTE','CAJERO','MOZO', 'REPARTIDOR') or @securityService.esDuenioDelPedido(#publicId)")
    @Operation(summary = "Buscar pedido por ID", description = "Recupera el estado y el detalle de un pedido. Accesible por el personal operativo o dinámicamente por el propio CLIENTE dueño del pedido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido encontrado con éxito"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - No es dueño del pedido ni cuenta con privilegios operativos", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content)
    })
    public ResponseEntity<PedidoResponse> buscarPorId(
            @Parameter(description = "UUID público del pedido a consultar", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID publicId) {
        return ResponseEntity.ok(pedidoService.buscarPorPublicId(publicId));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','GERENTE','CAJERO','MOZO','REPARTIDOR')")
    @Operation(summary = "Listar y filtrar todos los pedidos", description = "Obtiene el listado general de comandas aplicando filtros por modalidad, estado del ciclo de vida o fecha específica.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado de pedidos obtenido con éxito"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> buscarTodos(
            @Parameter(description = "Filtrar por tipo/modalidad de entrega") @RequestParam(required = false) ETipoPedido tipoPedido,
            @Parameter(description = "Filtrar por estado del ciclo de vida del pedido") @RequestParam(required = false) EEstadoPedido estadoPedido,
            @Parameter(description = "Filtrar por fecha exacta de realización (Format: YYYY-MM-DD)", example = "2026-06-16") @RequestParam(required = false) LocalDate fecha) {
        return ResponseEntity.ok(pedidoService.buscarTodos(tipoPedido, estadoPedido, fecha));
    }

    @PostMapping("/{pedidoPublicId}/detalles")
    @PreAuthorize("hasAnyRole('ADMIN','GERENTE','MOZO','CAJERO')")
    @Operation(summary = "Agregar un producto a la cuenta de una mesa", description = "Añade una línea de producto a una mesa sin cobrar y con la cuenta abierta. Lo hacen admin, gerente, mozo o cajero.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto añadido con éxito al detalle"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, producto agotado o pedido que no es de mesa", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo ADMIN, GERENTE, MOZO y CAJERO", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido o producto no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Mesa cobrada, cancelada o con la cuenta cerrada", content = @Content)
    })
    public ResponseEntity<DetallePedidoResponse> agregarDetalle(
            @Parameter(description = "UUID público del pedido al que se le suma el ítem", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID pedidoPublicId,
            @Valid @RequestBody DetallePedidoRequest request) {
        return ResponseEntity.ok(pedidoService.agregarDetalleAMesa(pedidoPublicId, request));
    }

    @DeleteMapping("/detalles/{detallePublicId}")
    @PreAuthorize("hasAnyRole('ADMIN','GERENTE','MOZO','CAJERO')")
    @Operation(summary = "Quitar un producto de la cuenta de una mesa", description = "Remueve una línea de detalle de una mesa sin cobrar y con la cuenta abierta. Carpa y sombrilla no se editan: se cancelan y se cargan de nuevo. Lo hacen admin, gerente, mozo o cajero.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Línea de detalle eliminada con éxito (Sin contenido)", content = @Content),
            @ApiResponse(responseCode = "400", description = "El pedido no es de una mesa", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Línea de detalle no encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Cuenta cerrada, o mesa cobrada o cancelada", content = @Content)
    })
    public ResponseEntity<Void> eliminarDetalle(
            @Parameter(description = "UUID público de la línea de detalle específica a remover", example = "c1b2a3f4-e5d6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID detallePublicId) {
        detallePedidoService.eliminarDetalle(detallePublicId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{pedidoPublicId}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN','GERENTE','CAJERO', 'MOZO') or @securityService.esDuenioDelPedido(#pedidoPublicId)")
    @Operation(summary = "Cancelar pedido estándar (No pagado)", description = "Da de baja y cancela un pedido que aún no fue transaccionado monetariamente. El repartidor no cancela pedidos.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Pedido cancelado con éxito", content = @Content),
            @ApiResponse(responseCode = "400", description = "El pedido no se puede cancelar en su estado actual", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content)
    })
    public ResponseEntity<Void> cancelarPedido(
            @Parameter(description = "UUID público del pedido a cancelar", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID pedidoPublicId) {
        pedidoService.cancelarPedido(pedidoPublicId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{pedidoPublicId}/cancelar-pagado")
    @PreAuthorize("hasAnyRole('CAJERO', 'GERENTE', 'ADMIN')")
    @Operation(summary = "Cancelar un pedido pagado", description = "Cancela un pedido ya cobrado (online o en el mostrador), también si ya fue entregado. No hay reembolso automático: el pago pasa a ANULADO y queda en pagos a devolver con el motivo y quién canceló, para devolverlo a mano (Mercado Pago o caja).")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Pedido cancelado; el pago quedó para devolver", content = @Content),
            @ApiResponse(responseCode = "400", description = "Motivo vacío o pedido ya cancelado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Requiere rol de administración/caja", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "El pedido no está pagado", content = @Content)
    })
    public ResponseEntity<Void> cancelarPedidoPagado(
            @Parameter(description = "UUID público del pedido pagado a cancelar", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d")
            @PathVariable UUID pedidoPublicId,
            @Valid @RequestBody CancelarPedidoPagadoDTO body) {
        pedidoService.cancelarPedidoPagadoConReembolso(pedidoPublicId, body.motivo());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cocina")
    @PreAuthorize("hasAnyRole('COCINERO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Pedidos de la cocina", description = "Pedidos pendientes, en preparación o listos, del más viejo al más nuevo. Roles: COCINERO, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo COCINERO, CAJERO, GERENTE y ADMIN", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> listarCocina() {
        return ResponseEntity.ok(pedidoService.listarCocina());
    }

    @GetMapping("/entregados")
    @PreAuthorize("hasAnyRole('MOZO','REPARTIDOR','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Entregados de hoy", description = "Pedidos de hoy con al menos un producto entregado, del más nuevo al más viejo. El mozo ve mesas; el repartidor, carpas y sombrillas; CAJERO, GERENTE y ADMIN, todo.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, REPARTIDOR, CAJERO, GERENTE y ADMIN", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> listarEntregadosDeHoy() {
        return ResponseEntity.ok(pedidoService.listarEntregadosDeHoy());
    }

    @GetMapping("/reparto")
    @PreAuthorize("hasAnyRole('REPARTIDOR','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Pedidos listos para repartir", description = "Pedidos de carpa o sombrilla listos para llevar, con su ubicación. Roles: REPARTIDOR, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo REPARTIDOR, CAJERO, GERENTE y ADMIN", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> listarReparto() {
        return ResponseEntity.ok(pedidoService.listarReparto());
    }

    @PatchMapping("/{pedidoPublicId}/preparando")
    @PreAuthorize("hasAnyRole('COCINERO','GERENTE','ADMIN')")
    @Operation(summary = "Marcar pedido en preparación", description = "Pasa a PREPARANDO los productos pendientes. Roles: COCINERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido actualizado"),
            @ApiResponse(responseCode = "403", description = "Solo COCINERO, GERENTE y ADMIN", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "No tiene productos pendientes, está cancelado o todavía no se pagó", content = @Content)
    })
    public ResponseEntity<PedidoResponse> preparando(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cambiarEstadoCocina(pedidoPublicId, EEstadoCocina.PREPARANDO));
    }

    @PatchMapping("/{pedidoPublicId}/listo")
    @PreAuthorize("hasAnyRole('COCINERO','GERENTE','ADMIN')")
    @Operation(summary = "Marcar pedido listo", description = "Pasa a LISTO los productos en preparación. Roles: COCINERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido actualizado"),
            @ApiResponse(responseCode = "403", description = "Solo COCINERO, GERENTE y ADMIN", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "No tiene productos en preparación, está cancelado o todavía no se pagó", content = @Content)
    })
    public ResponseEntity<PedidoResponse> listo(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cambiarEstadoCocina(pedidoPublicId, EEstadoCocina.LISTO));
    }

    @PatchMapping("/{pedidoPublicId}/entregado")
    @PreAuthorize("hasAnyRole('REPARTIDOR','MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Marcar pedido entregado", description = "Pasa a ENTREGADO los productos listos. El mozo entrega mesas; el repartidor, carpas y sombrillas. Si se paga al entregar, primero se cobra. Roles: MOZO, REPARTIDOR, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Pedido actualizado"),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, REPARTIDOR, CAJERO, GERENTE y ADMIN, o pedido de un tipo que el rol no opera", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "No tiene productos listos, está cancelado o falta cobrarlo", content = @Content)
    })
    public ResponseEntity<PedidoResponse> entregado(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cambiarEstadoCocina(pedidoPublicId, EEstadoCocina.ENTREGADO));
    }

    // ===================== Cuenta de mesa (6C.2) =====================

    @GetMapping("/mesas")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Estado de las mesas y sus cuentas pendientes", description = "Roles: MOZO, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, CAJERO, GERENTE y ADMIN", content = @Content)
    })
    public ResponseEntity<List<EstadoMesaDTO>> estadoMesas() {
        return ResponseEntity.ok(pedidoService.listarEstadoMesas());
    }

    @GetMapping("/mesas/pedidos-listos")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Pedidos de mesa listos para entregar", description = "Roles: MOZO, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado obtenido"),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, CAJERO, GERENTE y ADMIN", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> pedidosMesaListos() {
        return ResponseEntity.ok(pedidoService.listarPedidosMesaListos());
    }

    @GetMapping("/mesa/{numero}")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Cuenta abierta de una mesa", description = "Pedido sin pagar de la mesa indicada por número, esté la cuenta cerrada o no.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cuenta encontrada"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Mesa inexistente o sin cuenta abierta", content = @Content)
    })
    public ResponseEntity<PedidoResponse> cuentaDeMesa(
            @Parameter(description = "Número de la mesa", example = "12") @PathVariable int numero) {
        return ResponseEntity.ok(pedidoService.buscarCuentaDeMesa(numero));
    }

    @PatchMapping("/{pedidoPublicId}/cerrar-cuenta")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Cerrar la cuenta de una mesa", description = "Desde ese momento la mesa no acepta ni quita productos. Devuelve el detalle y el total para la precuenta.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cuenta cerrada"),
            @ApiResponse(responseCode = "400", description = "No es una mesa o la cuenta no tiene productos", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "La cuenta ya está cerrada, cobrada o cancelada", content = @Content)
    })
    public ResponseEntity<PedidoResponse> cerrarCuenta(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cerrarCuentaMesa(pedidoPublicId));
    }

    @PatchMapping("/{pedidoPublicId}/liberar-mesa")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Liberar una mesa sin consumo", description = "Descarta una cuenta abierta sin productos y deja la mesa libre.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Mesa liberada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "La cuenta tiene productos o ya no está abierta", content = @Content)
    })
    public ResponseEntity<Void> liberarMesa(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        pedidoService.liberarMesa(pedidoPublicId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{pedidoPublicId}/reabrir-cuenta")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Reabrir la cuenta de una mesa", description = "Vuelve a aceptar productos en una cuenta cerrada que todavía no se cobró.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cuenta reabierta"),
            @ApiResponse(responseCode = "400", description = "No es una mesa", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "La cuenta ya está abierta, cobrada o cancelada", content = @Content)
    })
    public ResponseEntity<PedidoResponse> reabrirCuenta(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.reabrirCuentaMesa(pedidoPublicId));
    }

    @GetMapping("/mesa/{numero}/historial")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Historial de cuentas de una mesa", description = "Todas las cuentas de la mesa (abiertas, pagadas y canceladas), de la más nueva a la más vieja. Fecha opcional.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historial obtenido"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Mesa inexistente", content = @Content)
    })
    public ResponseEntity<List<PedidoResponse>> historialDeMesa(
            @Parameter(description = "Número de la mesa", example = "1") @PathVariable int numero,
            @Parameter(description = "Fecha del pedido (AAAA-MM-DD)", example = "2026-12-02") @RequestParam(required = false) LocalDate fecha) {
        return ResponseEntity.ok(pedidoService.historialDeMesa(numero, fecha));
    }

    @PostMapping("/{pedidoPublicId}/cobrar-mesa")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','GERENTE','ADMIN')")
    @Operation(summary = "Cobrar la cuenta de una mesa", description = "Con la cuenta cerrada, registra el pago en EFECTIVO o MERCADO_PAGO (posnet) y devuelve el ticket para imprimir. El empleado que cobra sale del token.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cobro registrado. Devuelve el ticket."),
            @ApiResponse(responseCode = "400", description = "No es una mesa, no tiene productos o medio de pago no permitido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Cuenta sin cerrar, ya cobrada o cancelada", content = @Content)
    })
    public ResponseEntity<TicketPedidoDTO> cobrarMesa(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId,
                                                      @Valid @RequestBody CobroMesaRequest request) {
        return ResponseEntity.ok(pedidoService.cobrarMesa(pedidoPublicId, request.metodoPago()));
    }

    @GetMapping("/{pedidoPublicId}/cotizacion-efectivo")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','REPARTIDOR','GERENTE','ADMIN')")
    @Operation(summary = "Cotizar el cobro en efectivo de un pedido", description = "Calcula el total con el descuento por efectivo vigente. No registra nada. Roles: MOZO, REPARTIDOR, CAJERO, GERENTE y ADMIN.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cotización calculada"),
            @ApiResponse(responseCode = "400", description = "Pedido sin productos o con total 0", content = @Content),
            @ApiResponse(responseCode = "403", description = "Solo MOZO, REPARTIDOR, CAJERO, GERENTE y ADMIN, o pedido de un tipo que el rol no opera", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El pedido ya está cobrado, está cancelado o es una mesa con la cuenta abierta", content = @Content)
    })
    public ResponseEntity<CotizacionEfectivoDTO> cotizarEfectivo(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cotizarEfectivo(pedidoPublicId));
    }

    @PostMapping("/{pedidoPublicId}/cobrar-efectivo")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','REPARTIDOR','GERENTE','ADMIN')")
    @Operation(summary = "Cobrar un pedido en efectivo",
            description = "Registra el cobro en EFECTIVO de un pedido pendiente de pago, con el descuento por efectivo configurado, y devuelve el ticket para imprimir. "
                    + "El mozo solo cobra mesas (con la cuenta cerrada); el repartidor, solo carpas y sombrillas. El empleado que cobra sale del token. "
                    + "El pedido pasa a CONFIRMADO: un pedido de carpa o sombrilla entra a cocina en ese momento; una mesa ya estaba en cocina.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cobro registrado. Devuelve el ticket."),
            @ApiResponse(responseCode = "400", description = "Pedido sin productos o con total 0", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado o pedido de un tipo que el rol no opera", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El pedido ya está cobrado, está cancelado, tiene un pago en curso en Mercado Pago o es una mesa con la cuenta abierta", content = @Content)
    })
    public ResponseEntity<TicketPedidoDTO> cobrarEfectivo(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cobrarEfectivo(pedidoPublicId));
    }

    @PostMapping("/{pedidoPublicId}/cobrar-posnet")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','REPARTIDOR','GERENTE','ADMIN')")
    @Operation(summary = "Cobrar un pedido con posnet",
            description = "Registra que se cobró con el posnet de Mercado Pago (sin integración), por el total sin descuento, y devuelve el ticket. "
                    + "Mismo alcance y validaciones que cobrar-efectivo: el mozo, mesas con la cuenta cerrada; el repartidor, carpas y sombrillas.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cobro registrado. Devuelve el ticket."),
            @ApiResponse(responseCode = "400", description = "Pedido sin productos o con total 0", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado o pedido de un tipo que el rol no opera", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "El pedido ya está cobrado, está cancelado, tiene un pago en curso en Mercado Pago o es una mesa con la cuenta abierta", content = @Content)
    })
    public ResponseEntity<TicketPedidoDTO> cobrarPosnet(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.cobrarPosnet(pedidoPublicId));
    }

    @GetMapping("/{pedidoPublicId}/ticket")
    @PreAuthorize("hasAnyRole('MOZO','CAJERO','REPARTIDOR','GERENTE','ADMIN')")
    @Operation(summary = "Ticket de un pedido pagado", description = "Devuelve el ticket para reimprimirlo.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Ticket encontrado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido inexistente o todavía sin ticket", content = @Content)
    })
    public ResponseEntity<TicketPedidoDTO> ticketDePedido(@Parameter(description = "UUID público del pedido", example = "a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d") @PathVariable UUID pedidoPublicId) {
        return ResponseEntity.ok(pedidoService.ticketDePedido(pedidoPublicId));
    }
}