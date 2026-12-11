package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroComprobanteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ReservaPresencialDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ReservaPresencialResponseDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;

import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;

import java.util.List;
import java.util.UUID;

public interface IReservaCobroServicio {
    CobroComprobanteDTO registrarCobro(UUID reservaPublicId, MetodoPago metodo);
    CobroComprobanteDTO obtenerComprobante(UUID reservaPublicId);
    /** Con devolverDinero, el cobro anulado queda en pagos a devolver (C.6d). */
    ReservaDTO anularCobro(UUID reservaPublicId, String motivo, boolean devolverDinero);
    /**
     * Cancela una reserva pagada que todavía no empezó y deja su cobro para devolver, junto con las cocheras que
     * quedarían sin alojamiento (las cobradas, también para devolver). Todo o nada, con un mail por reserva (ADR 0017).
     *
     * @return las reservas canceladas; la primera es la pedida
     */
    List<ReservaEntity> cancelarConDevolucion(UUID reservaPublicId, String motivo);
    ReservaPresencialResponseDTO crearPresencial(ReservaPresencialDTO dto);
}