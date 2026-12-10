package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CotizacionEfectivoDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;


public interface IPagoPedidoGastronomicoService {

    TicketEntity registrarCobro(PedidoEntity pedido, EmpleadoEntity empleado, MetodoPago metodo);
    CotizacionEfectivoDTO cotizarEfectivo(PedidoEntity pedido);
}
