package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Schema(description = "Cobros de pedidos de un día, por medio de pago y por empleado. No incluye reservas")
public record CierreDiaDTO(
        LocalDate fecha,
        @Schema(description = "Efectivo + posnet + online, sin los anulados") double total,
        double efectivo,
        double posnet,
        @Schema(description = "Pagado por los clientes con el link de Mercado Pago") double online,
        @Schema(description = "Cantidad de cobros que suman al total") int cobros,
        @Schema(description = "Cobrado ese día y anulado después: no suma al total") double anulado,
        int cobrosAnulados,
        @Schema(description = "Cobros presenciales por empleado, el que más efectivo tiene primero") List<Empleado> empleados) {

    @Schema(description = "Lo que cobró un empleado")
    public record Empleado(
            @Schema(description = "Null: cobró un usuario que no es empleado (el admin)") UUID empleadoPublicId,
            String nombre,
            EtipoRol rol,
            @Schema(description = "Efectivo cobrado: lo que tiene que entregar") double efectivo,
            double posnet,
            @Schema(description = "Cobrado y anulado después: no suma a los otros importes") double anulado,
            int cobros) {
    }
}
