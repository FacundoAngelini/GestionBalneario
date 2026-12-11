package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Reservas.DTO.CancelarReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.CheckoutResponseDTO;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface IReservaServicio {
    ReservaEntity crearReservaInicial(ReservaDTO dto);
    CheckoutResponseDTO crearReservaYGenerarCheckout(ReservaDTO dto);
    ReservaDTO buscarPorPublicId(UUID publicId);
    void cancelarReservaConAnticipacion(CancelarReservaDTO dto);
    List<ReservaDTO> listarReservasConFiltros(EReservaEstado estado,
                                              LocalDate fechaDesde,
                                              LocalDate fechaHasta,
                                              UUID clientePublicId);
    void cancelarReservaPorPersonal(UUID reservaPublicId, boolean cancelarCocherasAsociadas);
    List<ReservaDTO> listarCocherasDependientes(UUID reservaPublicId);
    /**
     * La reserva y, detrás, las cocheras activas que quedarían sin alojamiento si se cancela: todas bloqueadas y
     * releídas con su pago. Quien la llama tiene que abrir la transacción en READ_COMMITTED.
     */
    List<ReservaEntity> bloquearConCocheras(UUID reservaPublicId);
    /** Cancela reservas ya bloqueadas y validadas, con su auditoría. No manda mails. */
    void marcarCanceladas(List<ReservaEntity> reservas, String detalle);
    void cancelarReservaPorExpiracion(UUID publicId);
    ReservaDTO reservarSinPago(ReservaDTO dto);
    void validarAnticipacionPagoEnBalneario(LocalDate fechaInicio);
    ReservaDTO resolverRevision(UUID reservaPublicId, String motivo);
    ReservaDTO confirmarReserva(UUID reservaPublicId);
    ReservaDTO rechazarReserva(UUID reservaPublicId);
}
