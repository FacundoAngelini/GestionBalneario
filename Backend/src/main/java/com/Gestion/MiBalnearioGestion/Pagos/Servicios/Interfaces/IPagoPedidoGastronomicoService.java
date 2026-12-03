package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.TicketDTO;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;

import java.util.UUID;

public interface IPagoPedidoGastronomicoService {
    TicketDTO procesarPagoPresencial(UUID pedidoPublicId,
                                     UUID empleadoPublicId,
                                     MetodoPago metodo);

    TicketEntity registrarCobro(PedidoEntity pedido, EmpleadoEntity empleado, MetodoPago metodo);
}
