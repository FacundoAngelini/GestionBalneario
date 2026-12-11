package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CierreDiaDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroDelDia;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoDetalleDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PagoResumenDTO;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.PaginaDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Mappers.PagoADevolverMapper;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/**
 * Listado y detalle de pagos (C.7): alcance por rol, paginado, estado de la devolución y datos del origen.
 * Sin base de datos: los repositorios y AlcancePagos son falsos. Las consultas (EXISTS y TYPE) se prueban a mano.
 */
@ExtendWith(MockitoExtension.class)
class PagoConsultaServiceTest {

    @Mock private IPagoRepository pagoRepository;
    @Mock private IPagoADevolverRepository pagoADevolverRepository;
    @Mock private AlcancePagos alcance;
    @Spy private PagoADevolverMapper mapper = new PagoADevolverMapper();

    @InjectMocks private PagoConsultaService servicio;

    private final ClienteEntity cliente =
            ClienteEntity.builder().nombre("Ana").apellido("Paz").email("ana@ejemplo.test").build();

    // ---- Cierre del día ----

    @Test
    void elCierreSeparaPorMedioYPorEmpleadoYNoSumaLosAnulados() {
        LocalDate dia = LocalDate.of(2026, 12, 10);
        UUID beto = UUID.randomUUID();
        UUID carla = UUID.randomUUID();
        when(pagoRepository.cobrosDePedidosEntre(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay())).thenReturn(List.of(
                cobro(900, MetodoPago.EFECTIVO, EestadoPago.PAGADO, null, beto, "Beto"),
                cobro(2700.10, MetodoPago.EFECTIVO, EestadoPago.PAGADO, null, beto, "Beto"),
                cobro(500, MetodoPago.EFECTIVO, EestadoPago.ANULADO, null, beto, "Beto"),
                cobro(4000, MetodoPago.MERCADO_PAGO, EestadoPago.PAGADO, null, carla, "Carla"),
                cobro(100, MetodoPago.EFECTIVO, EestadoPago.PAGADO, null, null, null),
                cobro(7000, MetodoPago.MERCADO_PAGO, EestadoPago.PAGADO, "mp-1", null, null)));

        CierreDiaDTO cierre = servicio.cierreDelDia(dia);

        assertEquals(14700.10, cierre.total());
        assertEquals(3700.10, cierre.efectivo());
        assertEquals(4000, cierre.posnet());
        assertEquals(7000, cierre.online());
        assertEquals(5, cierre.cobros());
        assertEquals(500, cierre.anulado());
        assertEquals(1, cierre.cobrosAnulados());
        // El pago online no aparece por empleado; el del admin, como "Sin empleado"
        assertEquals(List.of("Beto Paz", "Sin empleado", "Carla Paz"),
                cierre.empleados().stream().map(CierreDiaDTO.Empleado::nombre).toList());
        CierreDiaDTO.Empleado deBeto = cierre.empleados().getFirst();
        assertEquals(3600.10, deBeto.efectivo());
        assertEquals(500, deBeto.anulado());
        assertEquals(2, deBeto.cobros());
        assertEquals(4000, cierre.empleados().getLast().posnet());
    }

    private static CobroDelDia cobro(double monto, MetodoPago metodo, EestadoPago estado, String idMp, UUID empleado, String nombre) {
        return new CobroDelDia(monto, metodo, estado, idMp, empleado, nombre, nombre == null ? null : "Paz", null);
    }

    // ---- Alcance ----

    @Test
    void administracionSinTipoVeSoloReservas() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.RESERVA));
        assertEquals(ETipoPago.RESERVA, servicio.tipoSegunAlcance(null));
    }

    @Test
    void cajeroSinTipoVeSoloPedidos() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.PEDIDO));
        assertEquals(ETipoPago.PEDIDO, servicio.tipoSegunAlcance(null));
    }

    @Test
    void adminSinTipoVeTodosYPuedeElegir() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.allOf(ETipoPago.class));
        assertNull(servicio.tipoSegunAlcance(null));
        assertEquals(ETipoPago.PEDIDO, servicio.tipoSegunAlcance(ETipoPago.PEDIDO));
    }

    @Test
    void administracionQuePidePedidosRecibe403SinConsultar() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.RESERVA));
        assertThrows(AccessDeniedException.class,
                () -> servicio.listar(ETipoPago.PEDIDO, null, null, null, null, null, null, null, null));
        verifyNoInteractions(pagoRepository);
    }

    @Test
    void sinTiposPermitidosRecibe403() {
        when(alcance.tiposPermitidos()).thenReturn(Set.of());
        assertThrows(AccessDeniedException.class, () -> servicio.tipoSegunAlcance(null));
    }

    // ---- Validaciones y paginado ----

    @Test
    void fechasInvertidasDan400() {
        assertThrows(DatosInvalidoException.class, () -> servicio.listar(null, null, null, null, null,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), null, null));
        verifyNoInteractions(pagoRepository);
    }

    @Test
    void montosInvertidosDan400() {
        assertThrows(DatosInvalidoException.class,
                () -> servicio.listar(null, null, null, 500.0, 100.0, null, null, null, null));
    }

    @Test
    void tamanioYPaginaSeNormalizanYOrdenaPorFechaDescendente() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.allOf(ETipoPago.class));
        when(pagoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 0));

        servicio.listar(null, null, null, null, null, null, null, -3, 500);

        ArgumentCaptor<Pageable> pedido = ArgumentCaptor.forClass(Pageable.class);
        verify(pagoRepository).findAll(any(Specification.class), pedido.capture());
        assertEquals(0, pedido.getValue().getPageNumber());
        assertEquals(PagoConsultaService.TAMANIO_MAXIMO, pedido.getValue().getPageSize());
        assertEquals(Sort.by(Sort.Order.desc("fechaPago"), Sort.Order.desc("id")), pedido.getValue().getSort());
        verifyNoInteractions(pagoADevolverRepository); // página vacía: no consulta devoluciones
    }

    @Test
    void sinTamanioUsaVeinte() {
        assertEquals(20, PagoConsultaService.normalizarTamanio(null));
        assertEquals(20, PagoConsultaService.normalizarTamanio(0));
        assertEquals(7, PagoConsultaService.normalizarTamanio(7));
        assertEquals(2, PagoConsultaService.normalizarPagina(2));
    }

    // ---- Resumen ----

    @Test
    void elResumenTraeOrigenClienteYEstadoDeLaDevolucion() {
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.allOf(ETipoPago.class));
        PagoReservaEntity conPendiente = pagoReserva(1L, reserva());
        PagoPedidoLugarEntity devuelto = pagoPedido(2L, pedido());
        PagoReservaEntity sinDevolucion = pagoReserva(3L, reserva());
        when(pagoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(conPendiente, devuelto, sinDevolucion), PageRequest.of(0, 20), 3));
        when(pagoADevolverRepository.contarPorPagoYEstado(anyCollection())).thenReturn(List.of(
                new Object[]{1L, EEstadoDevolucion.DEVUELTO, 1L},
                new Object[]{1L, EEstadoDevolucion.PENDIENTE, 1L},
                new Object[]{2L, EEstadoDevolucion.DEVUELTO, 2L}));

        PaginaDTO<PagoResumenDTO> pagina = servicio.listar(null, null, null, null, null, null, null, null, null);

        assertEquals(3, pagina.totalElementos());
        PagoResumenDTO r = pagina.contenido().get(0);
        assertEquals(ETipoPago.RESERVA, r.tipo());
        assertEquals(conPendiente.getReserva().getPublicId(), r.origenPublicId());
        assertEquals("Ana Paz", r.clienteNombre());
        assertEquals("cajero1", r.cobradoPor());
        assertEquals(PagoResumenDTO.EstadoDevolucion.PENDIENTE, r.estadoDevolucion());

        PagoResumenDTO p = pagina.contenido().get(1);
        assertEquals(ETipoPago.PEDIDO, p.tipo());
        assertEquals(devuelto.getPedido().getPublicId(), p.origenPublicId());
        assertNull(p.cobradoPor());
        assertEquals(PagoResumenDTO.EstadoDevolucion.DEVUELTO, p.estadoDevolucion());

        assertEquals(PagoResumenDTO.EstadoDevolucion.NINGUNA, pagina.contenido().get(2).estadoDevolucion());
    }

    // ---- Detalle ----

    @Test
    void elCajeroNoVeElDetalleDeUnPagoDeReserva() {
        PagoReservaEntity pago = pagoReserva(1L, reserva());
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.PEDIDO));

        assertThrows(AccessDeniedException.class, () -> servicio.detalle(pago.getPublicId()));
        verifyNoInteractions(pagoADevolverRepository);
    }

    @Test
    void elGerenteVeElDetalleConEmailYSusDevoluciones() {
        PagoReservaEntity pago = pagoReserva(1L, reserva());
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.allOf(ETipoPago.class));
        when(alcance.veDatosDeContacto()).thenReturn(true);
        when(pagoADevolverRepository.findByPago_IdOrderByFechaRegistroDesc(1L))
                .thenReturn(List.of(aDevolver(pago, EEstadoDevolucion.PENDIENTE)));

        PagoDetalleDTO d = servicio.detalle(pago.getPublicId());

        assertEquals("ana@ejemplo.test", d.clienteEmail());
        assertEquals(List.of("Carpa 7"), d.reserva().recursos());
        assertEquals(EReservaEstado.CANCELADA, d.reserva().estado());
        assertNull(d.pedido());
        assertEquals(1, d.devoluciones().size());
        assertEquals("ana@ejemplo.test", d.devoluciones().get(0).clienteEmail());
        assertEquals(PagoResumenDTO.EstadoDevolucion.PENDIENTE, d.resumen().estadoDevolucion());
    }

    @Test
    void administracionVeElDetalleSinDatosDeContacto() {
        PagoReservaEntity pago = pagoReserva(1L, reserva());
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.RESERVA));
        when(alcance.veDatosDeContacto()).thenReturn(false);
        when(pagoADevolverRepository.findByPago_IdOrderByFechaRegistroDesc(1L))
                .thenReturn(List.of(aDevolver(pago, EEstadoDevolucion.DEVUELTO)));

        PagoDetalleDTO d = servicio.detalle(pago.getPublicId());

        assertNull(d.clienteEmail());
        assertNull(d.devoluciones().get(0).clienteEmail());
        assertEquals("Ana Paz", d.devoluciones().get(0).clienteNombre());
        assertEquals(PagoResumenDTO.EstadoDevolucion.DEVUELTO, d.resumen().estadoDevolucion());
    }

    @Test
    void elDetalleDeUnPedidoTraeLugarYEstados() {
        PagoPedidoLugarEntity pago = pagoPedido(2L, pedido());
        when(pagoRepository.findByPublicId(pago.getPublicId())).thenReturn(Optional.of(pago));
        when(alcance.tiposPermitidos()).thenReturn(EnumSet.of(ETipoPago.PEDIDO));
        when(pagoADevolverRepository.findByPago_IdOrderByFechaRegistroDesc(2L)).thenReturn(List.of());

        PagoDetalleDTO d = servicio.detalle(pago.getPublicId());

        assertNull(d.reserva());
        assertEquals("Carpa 7", d.pedido().lugar());
        assertEquals(EEstadoPedido.CONFIRMADO, d.pedido().estadoPedido());
        assertEquals(EEstadoCocina.LISTO, d.pedido().estadoCocina());
        assertEquals(PagoResumenDTO.EstadoDevolucion.NINGUNA, d.resumen().estadoDevolucion());
    }

    // ---- Datos de prueba ----

    private CarpaEntity carpa() {
        return CarpaEntity.builder().nombre("Carpa 7").build();
    }

    private ReservaEntity reserva() {
        return ReservaEntity.builder().publicId(UUID.randomUUID()).cliente(cliente)
                .estadoReserva(EReservaEstado.CANCELADA).fechaInicio(LocalDate.of(2026, 12, 20))
                .fechaFin(LocalDate.of(2026, 12, 21)).montoTotal(30000).recursos(List.of(carpa())).build();
    }

    private PedidoLugarEntity pedido() {
        return PedidoLugarEntity.builder().publicId(UUID.randomUUID()).cliente(cliente).pedido(carpa())
                .tipoPedido(ETipoPedido.CARPA).estadoPedido(EEstadoPedido.CONFIRMADO)
                .estadoCocina(EEstadoCocina.LISTO).build();
    }

    private PagoReservaEntity pagoReserva(Long id, ReservaEntity reserva) {
        return PagoReservaEntity.builder().id(id).publicId(UUID.randomUUID()).monto(30000)
                .eestadoPago(EestadoPago.PAGADO).fechaPago(LocalDate.of(2026, 12, 8))
                .metodoPago(MetodoPago.EFECTIVO).reserva(reserva).cobradoPor("cajero1").build();
    }

    private PagoPedidoLugarEntity pagoPedido(Long id, PedidoLugarEntity pedido) {
        return PagoPedidoLugarEntity.builder().id(id).publicId(UUID.randomUUID()).monto(8000)
                .eestadoPago(EestadoPago.ANULADO).fechaPago(LocalDate.of(2026, 12, 8))
                .metodoPago(MetodoPago.MERCADO_PAGO).pedido(pedido).build();
    }

    private PagoADevolverEntity aDevolver(PagoEntity pago, EEstadoDevolucion estado) {
        return PagoADevolverEntity.builder().publicId(UUID.randomUUID()).pago(pago)
                .monto(new BigDecimal("30000")).moneda("ARS").metodoPago(MetodoPago.EFECTIVO)
                .motivo(EMotivoDevolucion.COBRO_RESERVA_ANULADO).fechaRegistro(LocalDateTime.now())
                .estado(estado).fechaDevolucion(estado == EEstadoDevolucion.DEVUELTO ? LocalDate.now() : null)
                .build();
    }
}
