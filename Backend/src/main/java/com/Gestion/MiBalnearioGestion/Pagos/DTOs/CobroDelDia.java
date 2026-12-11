package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;

import java.util.UUID;

/** Un cobro de pedido con quien lo hizo (fila de IPagoRepository.cobrosDePedidosEntre). Empleado null: admin u online. */
public record CobroDelDia(double monto, MetodoPago metodoPago, EestadoPago estado, String paymentIdMp,
                          UUID empleadoPublicId, String nombre, String apellido, EtipoRol rol) {

    public boolean anulado() {
        return estado == EestadoPago.ANULADO;
    }

    /** Pagado por el cliente con el link de Mercado Pago; sin id de pago, MERCADO_PAGO es el posnet. */
    public boolean online() {
        return paymentIdMp != null;
    }

    public boolean efectivo() {
        return metodoPago == MetodoPago.EFECTIVO;
    }
}
