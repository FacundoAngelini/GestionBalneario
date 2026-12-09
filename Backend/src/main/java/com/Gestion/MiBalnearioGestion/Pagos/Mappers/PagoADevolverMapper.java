package com.Gestion.MiBalnearioGestion.Pagos.Mappers;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.DevolucionClienteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Arma los DTO a mano: el origen sale del tipo de pago (reserva o pedido), que puede venir como proxy. */
@Component
public class PagoADevolverMapper {

    /** De qué reserva o pedido es el pago a devolver, y de qué cliente. Todo null si la referencia no se reconoció. */
    public record Origen(PagoADevolverDTO.Origen tipo, UUID publicId, ClienteEntity cliente) {
        static final Origen DESCONOCIDO = new Origen(null, null, null);
    }

    public Origen origenDe(PagoADevolverEntity e) {
        Object pago = e.getPago() == null ? null : Hibernate.unproxy(e.getPago());
        if (pago instanceof PagoReservaEntity pr && pr.getReserva() != null) {
            return new Origen(PagoADevolverDTO.Origen.RESERVA, pr.getReserva().getPublicId(), pr.getReserva().getCliente());
        }
        if (pago instanceof PagoPedidoLugarEntity pp && pp.getPedido() != null) {
            return new Origen(PagoADevolverDTO.Origen.PEDIDO, pp.getPedido().getPublicId(), pp.getPedido().getCliente());
        }
        return Origen.DESCONOCIDO;
    }

    public PagoADevolverDTO convertToDTO(PagoADevolverEntity e) {
        Origen origen = origenDe(e);
        ClienteEntity cliente = origen.cliente();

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
                origen.tipo(),
                origen.publicId(),
                cliente == null ? null : (cliente.getNombre() + " " + cliente.getApellido()).trim(),
                cliente == null ? null : cliente.getEmail(),
                devolucion);
    }

    /** Versión para el cliente (C.6c): sin detalle interno, motivo del personal ni quién la registró. */
    public DevolucionClienteDTO convertToClienteDTO(PagoADevolverEntity e) {
        Origen origen = origenDe(e);
        boolean devuelto = e.getEstado() == EEstadoDevolucion.DEVUELTO;
        return new DevolucionClienteDTO(
                origen.tipo(),
                origen.publicId(),
                e.getMotivo(),
                e.getEstado(),
                e.getMonto(),
                e.getMoneda(),
                e.getMetodoPago(),
                e.getPaymentIdMp() != null,
                e.getFechaRegistro(),
                devuelto ? e.getFechaDevolucion() : null,
                devuelto ? e.getMontoDevuelto() : null);
    }
}
