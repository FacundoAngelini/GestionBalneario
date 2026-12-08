package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoADevolverDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.RegistrarDevolucionDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoADevolverMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pagos a devolver (C.6): listar lo pendiente o lo devuelto y registrar una devolución hecha a mano.
 * Sin base de datos: el repositorio y ActorActual son falsos; el mapper es el real.
 */
@ExtendWith(MockitoExtension.class)
class PagoADevolverServiceTest {

    @Mock private IPagoADevolverRepository repository;
    @Mock private ActorActual actorActual;
    @Spy private PagoADevolverMapper mapper = new PagoADevolverMapper();

    @InjectMocks private PagoADevolverService servicio;

    private final UUID id = UUID.randomUUID();
    private final EmpleadoEntity gerente = EmpleadoEntity.builder().nombre("Gerente").apellido("Uno").build();

    // ---- Listar ----

    @Test
    void listaLosPendientesConSuOrigenDeReservaOPedido() {
        // Prepara: un pago tardío de una reserva y la cancelación de un pedido cobrado en efectivo
        ClienteEntity cliente = ClienteEntity.builder().nombre("Ana").apellido("Paz").email("ana@ejemplo.test").build();
        ReservaEntity reserva = ReservaEntity.builder().publicId(UUID.randomUUID()).cliente(cliente).build();
        PagoReservaEntity pagoReserva = PagoReservaEntity.builder().reserva(reserva).build();
        PedidoLugarEntity pedido = PedidoLugarEntity.builder().publicId(UUID.randomUUID()).build();
        PagoPedidoLugarEntity pagoPedido = PagoPedidoLugarEntity.builder().pedido(pedido).build();
        when(repository.findByEstadoOrderByFechaRegistroAsc(EEstadoDevolucion.PENDIENTE)).thenReturn(List.of(
                fila(EMotivoDevolucion.PAGO_TARDIO, pagoReserva, MetodoPago.MERCADO_PAGO),
                fila(EMotivoDevolucion.CANCELACION_PEDIDO_PAGADO, pagoPedido, MetodoPago.EFECTIVO)));

        // Ejecuta
        List<PagoADevolverDTO> lista = servicio.listar(EEstadoDevolucion.PENDIENTE);

        // Verifica: origen, cliente y sin datos de devolución
        assertEquals(2, lista.size());
        assertEquals(PagoADevolverDTO.Origen.RESERVA, lista.get(0).origen());
        assertEquals(reserva.getPublicId(), lista.get(0).origenPublicId());
        assertEquals("Ana Paz", lista.get(0).clienteNombre());
        assertEquals("ana@ejemplo.test", lista.get(0).clienteEmail());
        assertNull(lista.get(0).devolucion());
        assertEquals(PagoADevolverDTO.Origen.PEDIDO, lista.get(1).origen());
        assertEquals(pedido.getPublicId(), lista.get(1).origenPublicId());
        assertNull(lista.get(1).clienteNombre()); // pedido para llevar sin cliente
        assertEquals(MetodoPago.EFECTIVO, lista.get(1).metodoPago());
        verify(repository, never()).findByEstadoOrderByFechaRegistroDevolucionDesc(any());
    }

    @Test
    void unaReferenciaDesconocidaSeListaSinOrigen() {
        when(repository.findByEstadoOrderByFechaRegistroAsc(EEstadoDevolucion.PENDIENTE))
                .thenReturn(List.of(fila(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, null, MetodoPago.MERCADO_PAGO)));

        PagoADevolverDTO dto = servicio.listar(EEstadoDevolucion.PENDIENTE).get(0);

        assertNull(dto.origen());
        assertNull(dto.origenPublicId());
    }

    @Test
    void listaLosDevueltosConLosDatosDeLaDevolucion() {
        PagoADevolverEntity devuelta = fila(EMotivoDevolucion.SEGUNDO_PAGO, null, MetodoPago.MERCADO_PAGO);
        devuelta.setEstado(EEstadoDevolucion.DEVUELTO);
        devuelta.setFechaDevolucion(LocalDate.now());
        devuelta.setMontoDevuelto(new BigDecimal("1500.00"));
        devuelta.setMotivoDevolucion("Devuelto desde el panel");
        devuelta.setDevueltoPor("gerente1");
        when(repository.findByEstadoOrderByFechaRegistroDevolucionDesc(EEstadoDevolucion.DEVUELTO)).thenReturn(List.of(devuelta));

        PagoADevolverDTO dto = servicio.listar(EEstadoDevolucion.DEVUELTO).get(0);

        assertEquals(EEstadoDevolucion.DEVUELTO, dto.estado());
        assertNotNull(dto.devolucion());
        assertEquals("gerente1", dto.devolucion().registradaPor());
        assertEquals(0, new BigDecimal("1500").compareTo(dto.devolucion().monto()));
        verify(repository, never()).findByEstadoOrderByFechaRegistroAsc(any());
    }

    // ---- Registrar la devolución ----

    @Test
    void registraLaDevolucionConQuienLaHizoTomadoDelToken() {
        // Prepara: un pago pendiente de $1500 registrado hace 2 días, y el gerente logueado
        PagoADevolverEntity fila = fila(EMotivoDevolucion.PAGO_TARDIO, null, MetodoPago.MERCADO_PAGO);
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.of(fila));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("gerente1", gerente));

        // Ejecuta: devolución completa con fecha de hoy
        PagoADevolverDTO dto = servicio.registrarDevolucion(id,
                new RegistrarDevolucionDTO(LocalDate.now(), new BigDecimal("1500.00"), "  Devuelto desde el panel de MP  "));

        // Verifica: pasa a DEVUELTO con fecha, monto, motivo sin espacios, usuario y empleado
        assertEquals(EEstadoDevolucion.DEVUELTO, fila.getEstado());
        assertEquals(LocalDate.now(), fila.getFechaDevolucion());
        assertEquals(0, new BigDecimal("1500").compareTo(fila.getMontoDevuelto()));
        assertEquals("Devuelto desde el panel de MP", fila.getMotivoDevolucion());
        assertEquals("gerente1", fila.getDevueltoPor());
        assertSame(gerente, fila.getDevueltoPorEmpleado());
        assertNotNull(fila.getFechaRegistroDevolucion());
        verify(repository).save(fila);
        assertEquals("gerente1", dto.devolucion().registradaPor());
    }

    @Test
    void aceptaUnaDevolucionParcial() {
        PagoADevolverEntity fila = fila(EMotivoDevolucion.SEGUNDO_PAGO, null, MetodoPago.MERCADO_PAGO);
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.of(fila));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("admin", null));

        servicio.registrarDevolucion(id, new RegistrarDevolucionDTO(LocalDate.now(), new BigDecimal("500"), "Parcial acordada"));

        assertEquals(EEstadoDevolucion.DEVUELTO, fila.getEstado());
        assertEquals(0, new BigDecimal("500").compareTo(fila.getMontoDevuelto()));
    }

    @Test
    void unPagoYaDevueltoNoSeRegistraDosVeces() {
        PagoADevolverEntity fila = fila(EMotivoDevolucion.PAGO_TARDIO, null, MetodoPago.MERCADO_PAGO);
        fila.setEstado(EEstadoDevolucion.DEVUELTO);
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.of(fila));

        assertThrows(EntidadExistenteException.class, () -> servicio.registrarDevolucion(id,
                new RegistrarDevolucionDTO(LocalDate.now(), BigDecimal.TEN, "Otra vez")));
        verify(repository, never()).save(any());
        verifyNoInteractions(actorActual);
    }

    @Test
    void unPagoQueNoExisteDa404() {
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> servicio.registrarDevolucion(id,
                new RegistrarDevolucionDTO(LocalDate.now(), BigDecimal.TEN, "Devuelto")));
    }

    @Test
    void elMontoNoPuedeSuperarElDelPago() {
        assertRechaza(new RegistrarDevolucionDTO(LocalDate.now(), new BigDecimal("1500.01"), "De más"));
    }

    @Test
    void elMontoTieneQueSerMayorACero() {
        assertRechaza(new RegistrarDevolucionDTO(LocalDate.now(), BigDecimal.ZERO, "Sin monto"));
    }

    @Test
    void laFechaNoPuedeSerFutura() {
        assertRechaza(new RegistrarDevolucionDTO(LocalDate.now().plusDays(1), BigDecimal.TEN, "Mañana"));
    }

    @Test
    void laFechaNoPuedeSerAnteriorAlPago() {
        assertRechaza(new RegistrarDevolucionDTO(LocalDate.now().minusDays(3), BigDecimal.TEN, "Antes del pago"));
    }

    @Test
    void elMotivoEsObligatorio() {
        assertRechaza(new RegistrarDevolucionDTO(LocalDate.now(), BigDecimal.TEN, "   "));
    }

    @Test
    void sinMontoInformadoPorMercadoPagoNoHayTope() {
        PagoADevolverEntity fila = fila(EMotivoDevolucion.REFERENCIA_NO_COINCIDE, null, MetodoPago.MERCADO_PAGO);
        fila.setMonto(null);
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.of(fila));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("admin", null));

        servicio.registrarDevolucion(id, new RegistrarDevolucionDTO(LocalDate.now(), new BigDecimal("999999"), "Según el panel"));

        assertEquals(EEstadoDevolucion.DEVUELTO, fila.getEstado());
    }

    /** Pendiente, de $1500, registrado hace 2 días: la validación falla con 400 y no se guarda nada. */
    private void assertRechaza(RegistrarDevolucionDTO dto) {
        PagoADevolverEntity fila = fila(EMotivoDevolucion.PAGO_TARDIO, null, MetodoPago.MERCADO_PAGO);
        when(repository.bloquearPorPublicId(id)).thenReturn(Optional.of(fila));

        assertThrows(DatosInvalidoException.class, () -> servicio.registrarDevolucion(id, dto));
        assertEquals(EEstadoDevolucion.PENDIENTE, fila.getEstado());
        verify(repository, never()).save(any());
    }

    private PagoADevolverEntity fila(EMotivoDevolucion motivo, com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity pago,
                                     MetodoPago metodo) {
        return PagoADevolverEntity.builder()
                .publicId(UUID.randomUUID())
                .pago(pago)
                .monto(new BigDecimal("1500.00"))
                .moneda("ARS")
                .metodoPago(metodo)
                .motivo(motivo)
                .detalle("detalle")
                .fechaRegistro(LocalDateTime.now().minusDays(2))
                .build();
    }
}
