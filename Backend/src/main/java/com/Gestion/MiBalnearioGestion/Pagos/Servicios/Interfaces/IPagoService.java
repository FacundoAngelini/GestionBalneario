package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces;

import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoReservaResponseDTO;

import java.util.UUID;

public interface IPagoService {
   void procesarNotificacionPago(String paymentIdMP);
    PagoReservaResponseDTO obtenerPagoPorReserva(UUID reservaPublicId);
    void cancelarPagoYReserva(UUID reservaPublicId);
    PagoDTO obtenerPagoPorPedido(UUID pedidoPublicId);

}
