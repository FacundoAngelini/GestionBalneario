package com.Gestion.MiBalnearioGestion.Pagos.Mappers;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Arma el DTO a mano: el origen sale del tipo de pago (reserva o pedido), que puede venir como proxy. */
@Component
public class PagoADevolverMapper {

    public PagoADevolverDTO convertToDTO(PagoADevolverEntity e) {
        PagoADevolverDTO.Origen origen = null;
        UUID origenPublicId = null;
        ClienteEntity cliente = null;

        Object pago = e.getPago() == null ? null : Hibernate.unproxy(e.getPago());
        if (pago instanceof PagoReservaEntity pr && pr.getReserva() != null) {
            origen = PagoADevolverDTO.Origen.RESERVA;
            origenPublicId = pr.getReserva().getPublicId();
            cliente = pr.getReserva().getCliente();
        } else if (pago instanceof PagoPedidoLugarEntity pp && pp.getPedido() != null) {
            origen = PagoADevolverDTO.Origen.PEDIDO;
            origenPublicId = pp.getPedido().getPublicId();
            cliente = pp.getPedido().getCliente();
        }

        PagoADevolverDTO.Devolucion devolucion = e.getEstado() == EEstadoDevolucion.DEVUELTO
                ? new PagoADevolverDTO.Devolucion(e.getFechaDevolucion(), e.getMontoDevuelto(),
                        e.getMotivoDevolucion(), e.getDevueltoPor(), e.getFechaRegistroDevolucion())
                : null;

        return new PagoADevolverDTO(
                e.getPublicId(),
                e.getEstado(),
                e.getMotivo(),
                e.getDetalle(),
                e.getMonto(),
                e.getMoneda(),
                e.getMetodoPago(),
                e.getPaymentIdMp(),
                e.getFechaRegistro(),
                origen,
                origenPublicId,
                cliente == null ? null : (cliente.getNombre() + " " + cliente.getApellido()).trim(),
                cliente == null ? null : cliente.getEmail(),
                devolucion);
    }
}
