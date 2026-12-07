package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroComprobanteDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.ConfiguracionPagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Reservas.DTO.ReservaDTO;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.IReservaServicio;
import com.Gestion.MiBalnearioGestion.Reservas.Servicio.ReservaAuditoriaServicio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Cobro presencial de reservas (POST /reservas/{id}/cobro): el descuento por efectivo sale solo de la
 * configuración que define el admin; quien cobra no manda ni elige ningún porcentaje.
 *
 * Sin base de datos: repositorios, auditoría, mail y configuración son falsos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaCobroServicioTest {

    @Mock private ReservaRepository reservaRepository;
    @Mock private IPagoRepository pagoRepository;
    @Mock private ITicketRepository ticketRepository;
    @Mock private IReservaServicio reservaServicio;
    @Mock private ReservaAuditoriaServicio auditoria;
    @Mock private ActorActual actorActual;
    @Mock private ConfiguracionPagoService configuracionPago;
    @Mock private Notificador notificador;
    @Mock private MercadoPagoService mercadoPagoService;

    @InjectMocks private ReservaCobroServicio cobroServicio;

    @Test
    void elCobroDeUnaReservaUsaElDescuentoConfigurado() {
        // Prepara: una reserva confirmada de $20000 sin cobrar, un cajero logueado y un descuento
        // configurado del 10 %. Los repositorios falsos devuelven lo que se guarda.
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = ReservaEntity.builder()
                .publicId(id)
                .estadoReserva(EReservaEstado.CONFIRMADA)
                .montoTotal(20000.0)
                .fechaInicio(LocalDate.now())
                .fechaFin(LocalDate.now())
                .cliente(ClienteEntity.builder().nombre("Cliente").email("cliente@ejemplo.test").build())
                .recursos(new ArrayList<>())
                .build();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("cajero", null));
        when(configuracionPago.obtener()).thenReturn(ConfiguracionPagoEntity.builder().descuentoEfectivo(10.0).build());
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(reservaServicio.buscarPorPublicId(id)).thenReturn(new ReservaDTO());

        // Ejecuta: cobra la reserva en efectivo; registrarCobro solo recibe la reserva y el medio de pago
        CobroComprobanteDTO comprobante = cobroServicio.registrarCobro(id, MetodoPago.EFECTIVO);

        // Verifica: el comprobante muestra $20000, 10 % ($2000) de descuento y $18000 a pagar
        assertEquals(20000.0, comprobante.subtotal());
        assertEquals(10.0, comprobante.descuentoPorcentaje());
        assertEquals(2000.0, comprobante.descuentoMonto());
        assertEquals(18000.0, comprobante.total());
        // Verifica: el pago guardado tiene el mismo descuento y monto, y lo cobró el usuario del token
        ArgumentCaptor<PagoEntity> pago = ArgumentCaptor.forClass(PagoEntity.class);
        verify(pagoRepository).save(pago.capture());
        PagoReservaEntity pagoReserva = (PagoReservaEntity) pago.getValue();
        assertEquals(10.0, pagoReserva.getDescuento());
        assertEquals(18000.0, pagoReserva.getMonto());
        assertEquals("cajero", pagoReserva.getCobradoPor());
    }

    @Test
    void conTarjetaNoHayDescuentoNiSeConsultaLaConfiguracion() {
        // Prepara: una reserva pendiente de $20000 que se paga en el balneario
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE);
        prepararCobro(id, reserva);

        // Ejecuta: se cobra con tarjeta en el posnet
        CobroComprobanteDTO comprobante = cobroServicio.registrarCobro(id, MetodoPago.TARJETA);

        // Verifica: total completo, sin descuento, medio TARJETA, y la reserva queda confirmada
        assertEquals(20000.0, comprobante.total());
        assertEquals(0.0, comprobante.descuentoPorcentaje());
        assertEquals(MetodoPago.TARJETA, comprobante.metodoPago());
        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
        verifyNoInteractions(configuracionPago);
    }

    @Test
    void conMercadoPagoPorPosnetNoHayDescuento() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.CONFIRMADA);
        prepararCobro(id, reserva);

        CobroComprobanteDTO comprobante = cobroServicio.registrarCobro(id, MetodoPago.MERCADO_PAGO);

        assertEquals(20000.0, comprobante.total());
        assertEquals(0.0, comprobante.descuentoMonto());
        assertEquals(MetodoPago.MERCADO_PAGO, comprobante.metodoPago());
        verifyNoInteractions(configuracionPago);
    }

    @Test
    void conTransferenciaSeRechazaSinGuardarNada() {
        UUID id = UUID.randomUUID();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva(id, EReservaEstado.CONFIRMADA)));

        assertThrows(DatosInvalidoException.class, () -> cobroServicio.registrarCobro(id, MetodoPago.TRANSFERENCIA));
        verifyNoInteractions(pagoRepository, ticketRepository);
    }

    @Test
    void unaReservaVencidaNoSePuedeCobrar() {
        UUID id = UUID.randomUUID();
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva(id, EReservaEstado.VENCIDA)));

        assertThrows(DatosInvalidoException.class, () -> cobroServicio.registrarCobro(id, MetodoPago.EFECTIVO));
        verifyNoInteractions(pagoRepository, ticketRepository);
    }

    @Test
    void conUnPagoEnProcesoEnMercadoPagoNoSeCobra() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE);
        reserva.setPagosReservaaa(PagoReservaEntity.builder()
                .eestadoPago(EestadoPago.EN_PROCESO).preferenceIdMp("pref-1").reserva(reserva).build());
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));

        assertThrows(EntidadExistenteException.class, () -> cobroServicio.registrarCobro(id, MetodoPago.EFECTIVO));
        verifyNoInteractions(pagoRepository, ticketRepository, mercadoPagoService);
    }

    @Test
    void cobrarEnElMostradorUnaReservaOnlineInvalidaElLinkYUsaElMismoPago() {
        UUID id = UUID.randomUUID();
        ReservaEntity reserva = reserva(id, EReservaEstado.PENDIENTE);
        PagoReservaEntity pagoOnline = PagoReservaEntity.builder()
                .eestadoPago(EestadoPago.PENDIENTE).metodoPago(MetodoPago.MERCADO_PAGO).preferenceIdMp("pref-1").reserva(reserva).build();
        reserva.setPagosReservaaa(pagoOnline);
        prepararCobro(id, reserva);

        cobroServicio.registrarCobro(id, MetodoPago.TARJETA);

        verify(mercadoPagoService).invalidarPreferenciaPago(eq("pref-1"), any());
        assertEquals(EestadoPago.PAGADO, pagoOnline.getEestadoPago());
        assertEquals(MetodoPago.TARJETA, pagoOnline.getMetodoPago());
        assertEquals(EReservaEstado.CONFIRMADA, reserva.getEstadoReserva());
    }

    private ReservaEntity reserva(UUID id, EReservaEstado estado) {
        return ReservaEntity.builder()
                .publicId(id)
                .estadoReserva(estado)
                .montoTotal(20000.0)
                .fechaInicio(LocalDate.now())
                .fechaFin(LocalDate.now())
                .cliente(ClienteEntity.builder().nombre("Cliente").email("cliente@ejemplo.test").build())
                .recursos(new ArrayList<>())
                .build();
    }

    private void prepararCobro(UUID id, ReservaEntity reserva) {
        when(reservaRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(reserva));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("cajero", null));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(reservaServicio.buscarPorPublicId(id)).thenReturn(new ReservaDTO());
    }
}
