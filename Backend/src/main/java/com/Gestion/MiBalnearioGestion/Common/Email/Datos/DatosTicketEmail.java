package com.Gestion.MiBalnearioGestion.Common.Email.Datos;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;

import java.time.LocalDateTime;
import java.util.UUID;

public record DatosTicketEmail(
        Long id,
        UUID publicId,
        LocalDateTime fecha,
        Double total
) {

    public static DatosTicketEmail de(TicketEntity ticket) {
        return new DatosTicketEmail(
                ticket.getId(),
                ticket.getPublicId(),
                ticket.getFechaTicket(),
                ticket.getTotal());
    }
}