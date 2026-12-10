package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoLugarDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.PedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.CarpaRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * el pedido online exige la reserva confirmada del lugar para hoy y guarda el link de pago;
 * "mis pedidos" lista los del cliente del token y devuelve el link solo mientras el pedido no venció.
 *
 * Sin base de datos: repositorios, Mercado Pago y notificador son falsos. El mapper es el real, así se prueba
 * también el vencimiento que calcula (creación + 10 minutos).
 */
@ExtendWith(MockitoExtension.class)
class PedidoServicePedidoClienteTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private ClientesRepository clienteRepository;
    @Mock private CarpaRepositorio carpaRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private IDetallePedidoService detallePedidoService;
    @Mock private IPagoRepository pagoRepository;
    @Mock private MercadoPagoService mercadoPagoService;
    @Mock private Notificador notificador;
    @Mock private ActorActual actorActual;
    @Spy private PedidoMapper pedidoMapper = new PedidoMapper();

    @InjectMocks private PedidoService pedidoService;

    private static final String LINK = "https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=123";

    private final ClienteEntity cliente = ClienteEntity.builder()
            .publicId(UUID.randomUUID()).nombre("Ana").email("ana@example.com").build();
    private final CarpaEntity carpa = CarpaEntity.builder()
            .publicId(UUID.randomUUID()).numero(12).pasillo(3).build();

    // ---------- POST /pedidos/lugar/online ----------

    @Test
    void sinReservaConfirmadaDelLugarParaHoyNoSeCreaElPedido() {
        // Prepara: cliente y carpa existen, pero no tiene esa carpa reservada (confirmada) para hoy
        prepararClienteYCarpa();
        when(reservaRepository.clienteTieneRecursoReservadoEn(any(), any(), any(), any())).thenReturn(false);
        // Ejecuta y verifica: 422 (AccionInvalidaException)
        assertThrows(AccionInvalidaException.class, () -> pedidoService.crearPedidoLugarOnline(dto()));
        // Verifica: no se guardó el pedido ni se creó el link de Mercado Pago
        verify(pedidoRepository, never()).save(any());
        verifyNoInteractions(mercadoPagoService, pagoRepository, notificador);
    }

    @Test
    void conReservaConfirmadaSeCreaElPedidoYSeGuardaElLinkDePago() {
        // Prepara: el cliente tiene la carpa reservada para hoy y Mercado Pago devuelve la preferencia
        prepararClienteYCarpa();
        when(reservaRepository.clienteTieneRecursoReservadoEn(
                cliente.getPublicId(), carpa.getPublicId(), EReservaEstado.CONFIRMADA, LocalDate.now())).thenReturn(true);
        when(pedidoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(detallePedidoService.crearDetallePedido(any(), any())).thenAnswer(inv -> DetallePedidoEntity.builder()
                .publicId(UUID.randomUUID()).cantidad(1).precio(5000.0)
                .producto(ProductoEntity.builder().nombre("Licuado").build())
                .pedido(inv.getArgument(1)).build());
        when(mercadoPagoService.crearPreferenciaPago(any(), anyDouble(), anyString(), anyInt(), any(), any()))
                .thenReturn(new MercadoPagoService.PreferenciaMP("pref-123", LINK));

        // Ejecuta
        PedidoResponse response = pedidoService.crearPedidoLugarOnline(dto());

        // Verifica: la preferencia vence a los 10 minutos y el link queda guardado en el pago
        verify(mercadoPagoService).crearPreferenciaPago(any(), eq(5000.0), anyString(),
                eq(PedidoLugarEntity.MINUTOS_PARA_PAGAR_ONLINE), eq(MercadoPagoService.OperacionPago.PEDIDO), any());
        ArgumentCaptor<PagoEntity> pagos = ArgumentCaptor.forClass(PagoEntity.class);
        verify(pagoRepository, atLeastOnce()).save(pagos.capture());
        PagoPedidoLugarEntity pago = (PagoPedidoLugarEntity) pagos.getValue();
        assertEquals(LINK, pago.getLinkPagoMp());
        assertEquals("pref-123", pago.getPreferenceIdMp());
        // Verifica: la respuesta trae el link, la hora y el vencimiento a los 10 minutos
        assertEquals(LINK, response.getLinkPago());
        assertEquals(EEstadoPedido.PENDIENTE_PAGO, response.getEstadoPedido());
        assertNotNull(response.getFechaCreacion());
        assertEquals(response.getFechaCreacion().plusMinutes(10), response.getVencimientoPago());
    }

    // ---------- GET /pedidos/mios ----------

    @Test
    void misPedidosSinClienteAsociadoDevuelveListaVacia() {
        // Prepara: el usuario del token no es un cliente
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("empleado1", null));
        when(clienteRepository.findByUsuario_Credencial_NombreUsuario("empleado1")).thenReturn(Optional.empty());
        // Ejecuta y verifica: lista vacía, sin consultar pedidos
        assertTrue(pedidoService.listarDelCliente().isEmpty());
        verifyNoInteractions(pedidoRepository);
    }

    @Test
    void misPedidosBuscaPorElClienteDelTokenYDevuelveElLinkSoloSiNoVencio() {
        // Prepara: el cliente del token tiene un pedido sin pagar vigente, uno vencido y uno pagado
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("ana", null));
        when(clienteRepository.findByUsuario_Credencial_NombreUsuario("ana")).thenReturn(Optional.of(cliente));
        PedidoLugarEntity vigente = pedido(EEstadoPedido.PENDIENTE_PAGO, LocalDateTime.now().minusMinutes(3));
        PedidoLugarEntity vencido = pedido(EEstadoPedido.PENDIENTE_PAGO, LocalDateTime.now().minusMinutes(11));
        PedidoLugarEntity pagado = pedido(EEstadoPedido.CONFIRMADO, LocalDateTime.now().minusMinutes(2));
        when(pedidoRepository.findByCliente_PublicIdOrderByFechaCreacionDesc(cliente.getPublicId()))
                .thenReturn(List.<PedidoEntity>of(pagado, vigente, vencido));
        when(pagoRepository.findPagoPorPedidoLugar(vigente.getPublicId()))
                .thenReturn(Optional.of(pagoPendienteConLink(vigente)));

        // Ejecuta
        List<PedidoResponse> lista = pedidoService.listarDelCliente();

        // Verifica: mismo orden que el repositorio; el link solo en el vigente
        assertEquals(3, lista.size());
        assertNull(lista.get(0).getLinkPago());
        assertNull(lista.get(0).getVencimientoPago()); // pagado: no vence
        assertEquals(LINK, lista.get(1).getLinkPago());
        assertEquals(vigente.getFechaCreacion().plusMinutes(10), lista.get(1).getVencimientoPago());
        assertNull(lista.get(2).getLinkPago());
        assertNotNull(lista.get(2).getVencimientoPago()); // vencido: trae el vencimiento, pero sin link
        // Verifica: solo se consultó el pago del pedido vigente
        verify(pagoRepository).findPagoPorPedidoLugar(vigente.getPublicId());
        verifyNoMoreInteractions(pagoRepository);
    }

    @Test
    void misPedidosNoDevuelveElLinkSiElPagoYaNoEstaPendiente() {
        // Prepara: pedido sin pagar vigente, pero el pago ya está EN_PROCESO en Mercado Pago
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("ana", null));
        when(clienteRepository.findByUsuario_Credencial_NombreUsuario("ana")).thenReturn(Optional.of(cliente));
        PedidoLugarEntity vigente = pedido(EEstadoPedido.PENDIENTE_PAGO, LocalDateTime.now().minusMinutes(1));
        when(pedidoRepository.findByCliente_PublicIdOrderByFechaCreacionDesc(cliente.getPublicId()))
                .thenReturn(List.<PedidoEntity>of(vigente));
        PagoPedidoLugarEntity pago = pagoPendienteConLink(vigente);
        pago.setEestadoPago(EestadoPago.EN_PROCESO);
        when(pagoRepository.findPagoPorPedidoLugar(vigente.getPublicId())).thenReturn(Optional.of(pago));
        // Ejecuta y verifica: sin link
        assertNull(pedidoService.listarDelCliente().get(0).getLinkPago());
    }

    // ---------- ayudas ----------

    private void prepararClienteYCarpa() {
        when(clienteRepository.findByPublicId(cliente.getPublicId())).thenReturn(Optional.of(cliente));
        when(carpaRepository.findByPublicId(carpa.getPublicId())).thenReturn(Optional.of(carpa));
    }

    private PedidoLugarDTO dto() {
        return PedidoLugarDTO.builder()
                .tipoPedido(ETipoPedido.CARPA)
                .recursoPublicId(carpa.getPublicId())
                .clienteId(cliente.getPublicId())
                .pedidos(List.of(new DetallePedidoRequest(1, UUID.randomUUID())))
                .build();
    }

    /** Pedido online de carpa del cliente, sin productos. */
    private PedidoLugarEntity pedido(EEstadoPedido estado, LocalDateTime creado) {
        return PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .tipoPedido(ETipoPedido.CARPA)
                .estadoPedido(estado)
                .cliente(cliente)
                .pedido(carpa)
                .fechaPedido(creado.toLocalDate())
                .fechaCreacion(creado)
                .build();
    }

    private PagoPedidoLugarEntity pagoPendienteConLink(PedidoLugarEntity pedido) {
        return PagoPedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .eestadoPago(EestadoPago.PENDIENTE)
                .preferenceIdMp("pref-123")
                .linkPagoMp(LINK)
                .pedido(pedido)
                .build();
    }
}
