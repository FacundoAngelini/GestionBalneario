package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

/** Una fila del listado de pagos (C.7). */
public record PagoResumenDTO(
        UUID publicId,
        ETipoPago tipo,
        double monto,
        @Schema(description = "Porcentaje de descuento aplicado")
        double descuento,
        MetodoPago metodoPago,
        EestadoPago estadoPago,
        LocalDate fechaPago,
        @Schema(description = "UUID de la reserva o del pedido")
        UUID origenPublicId,
        String clienteNombre,
        @Schema(description = "Quién cobró; solo en reservas")
        String cobradoPor,
        @Schema(description = "NINGUNA si no tiene pagos a devolver; PENDIENTE si alguno falta devolver; DEVUELTO si todos se devolvieron")
        EstadoDevolucion estadoDevolucion
) {
    public enum EstadoDevolucion { NINGUNA, PENDIENTE, DEVUELTO }
}
