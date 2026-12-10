package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Auth.Security.ActorActual;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoADevolverRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Cancelar un pedido ya pagado (PATCH /pedidos/{id}/cancelar-pagado, C.6): el pedido se lee bloqueado, el pago
 * pasa a ANULADO y el cobro queda en pagos_a_devolver (CANCELACION_PEDIDO_PAGADO) con el monto, el método y quién
 * canceló. No hay reembolso por la API: se devuelve a mano. Sin base de datos.
 */
@ExtendWith(MockitoExtension.class)
class PedidoServiceCancelarPagadoTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private IPagoRepository pagoRepository;
    @Mock private IPagoADevolverRepository pagoADevolverRepository;
    @Mock private ActorActual actorActual;
    @Mock private Notificador notificador;

    @InjectMocks private PedidoService pedidoService;

    private final UUID id = UUID.randomUUID();

    @Test
    void unPedidoPagadoOnlineQuedaADevolverDesdeMercadoPago() {
        // Prepara: pedido de carpa confirmado, pagado online con id de Mercado Pago
        PedidoLugarEntity pedido = pedido(EEstadoPedido.CONFIRMADO, null);
        PagoPedidoLugarEntity pago = pago(pedido, MetodoPago.MERCADO_PAGO, "MP-123");
        prepararCancelacion(pedido, pago);

        // Ejecuta
        pedidoService.cancelarPedidoPagadoConReembolso(id, "  El cliente se fue  ");

        // Verifica: lectura con bloqueo, pedido cancelado, pago anulado (no rechazado)
        verify(pedidoRepository).bloquearPorPublicId(id);
        verify(pedidoRepository, never()).findByPublicId(any());
        assertEquals(EEstadoPedido.CANCELADO, pedido.getEstadoPedido());
        assertEquals(EestadoPago.ANULADO, pago.getEestadoPago());

        PagoADevolverEntity fila = filaGuardada();
        assertEquals(EMotivoDevolucion.CANCELACION_PEDIDO_PAGADO, fila.getMotivo());
        assertEquals(EEstadoDevolucion.PENDIENTE, fila.getEstado());
        assertSame(pago, fila.getPago());
        assertEquals("MP-123", fila.getPaymentIdMp());
        assertEquals(0, new BigDecimal("2500.0").compareTo(fila.getMonto()));
        assertEquals("ARS", fila.getMoneda());
        assertEquals(MetodoPago.MERCADO_PAGO, fila.getMetodoPago());
        assertNotNull(fila.getFechaRegistro());
        assertTrue(fila.getDetalle().contains("cajero1"));
        assertTrue(fila.getDetalle().contains("El cliente se fue"));
        assertTrue(fila.getDetalle().contains("desde Mercado Pago"));
    }

    @Test
    void unPedidoCobradoEnEfectivoQuedaADevolverSinIdDeMercadoPago() {
        PedidoLugarEntity pedido = pedido(EEstadoPedido.CONFIRMADO, null);
        PagoPedidoLugarEntity pago = pago(pedido, MetodoPago.EFECTIVO, null);
        prepararCancelacion(pedido, pago);

        pedidoService.cancelarPedidoPagadoConReembolso(id, "Producto en mal estado");

        PagoADevolverEntity fila = filaGuardada();
        assertNull(fila.getPaymentIdMp());
        assertEquals(MetodoPago.EFECTIVO, fila.getMetodoPago());
        assertTrue(fila.getDetalle().contains("mismo medio"));
    }

    @Test
    void sePuedeCancelarUnPedidoYaEntregado() {
        PedidoLugarEntity pedido = pedido(EEstadoPedido.CONFIRMADO, null);
        pedido.setEstadoCocina(EEstadoCocina.ENTREGADO);
        PagoPedidoLugarEntity pago = pago(pedido, MetodoPago.TARJETA, null);
        prepararCancelacion(pedido, pago);

        assertDoesNotThrow(() -> pedidoService.cancelarPedidoPagadoConReembolso(id, "Reclamo del cliente"));

        assertEquals(EEstadoPedido.CANCELADO, pedido.getEstadoPedido());
        verify(pagoADevolverRepository).save(any());
    }

    @Test
    void conClienteSeAvisaPorMailDespuesDelCommit() {
        ClienteEntity cliente = ClienteEntity.builder().nombre("Ana").apellido("Paz").email("ana@ejemplo.test").build();
        PedidoLugarEntity pedido = pedido(EEstadoPedido.CONFIRMADO, cliente);
        prepararCancelacion(pedido, pago(pedido, MetodoPago.MERCADO_PAGO, "MP-9"));

        pedidoService.cancelarPedidoPagadoConReembolso(id, "Sin stock de lo pedido");

        verify(notificador).despuesDelCommit(eq("pedido cancelado con pago anulado"), any());
    }

    @Test
    void sinPagoPagadoNoQuedaNadaADevolver() {
        // Dato inconsistente: pedido confirmado con el pago en otro estado. Se cancela, pero no se inventa una devolución.
        PedidoLugarEntity pedido = pedido(EEstadoPedido.CONFIRMADO, null);
        PagoPedidoLugarEntity pago = pago(pedido, MetodoPago.MERCADO_PAGO, null);
        pago.setEestadoPago(EestadoPago.PENDIENTE);
        prepararCancelacion(pedido, pago);

        pedidoService.cancelarPedidoPagadoConReembolso(id, "Motivo de prueba");

        assertEquals(EestadoPago.ANULADO, pago.getEestadoPago());
        verify(pagoADevolverRepository, never()).save(any());
    }

    @Test
    void unPedidoYaCanceladoDa400() {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido(EEstadoPedido.CANCELADO, null)));

        assertThrows(DatosInvalidoException.class, () -> pedidoService.cancelarPedidoPagadoConReembolso(id, "Motivo válido"));
        verifyNoInteractions(pagoADevolverRepository, pagoRepository);
    }

    @Test
    void unPedidoSinPagarNoSeCancelaComoPagado() {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido(EEstadoPedido.PENDIENTE_PAGO, null)));

        assertThrows(AccionInvalidaException.class, () -> pedidoService.cancelarPedidoPagadoConReembolso(id, "Motivo válido"));
        verifyNoInteractions(pagoADevolverRepository, pagoRepository);
    }

    @Test
    void elMotivoEsObligatorio() {
        assertThrows(DatosInvalidoException.class, () -> pedidoService.cancelarPedidoPagadoConReembolso(id, "  "));
        verifyNoInteractions(pedidoRepository, pagoADevolverRepository);
    }

    @Test
    void unPedidoQueNoExisteDa404() {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> pedidoService.cancelarPedidoPagadoConReembolso(id, "Motivo válido"));
    }

    private void prepararCancelacion(PedidoLugarEntity pedido, PagoPedidoLugarEntity pago) {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        when(pagoRepository.findPagoPorPedidoLugar(id)).thenReturn(Optional.of(pago));
        when(actorActual.obtener()).thenReturn(new ActorActual.Actor("cajero1", null));
    }

    private PagoADevolverEntity filaGuardada() {
        ArgumentCaptor<PagoADevolverEntity> captor = ArgumentCaptor.forClass(PagoADevolverEntity.class);
        verify(pagoADevolverRepository).save(captor.capture());
        return captor.getValue();
    }

    private PedidoLugarEntity pedido(EEstadoPedido estado, ClienteEntity cliente) {
        return PedidoLugarEntity.builder()
                .publicId(id)
                .tipoPedido(ETipoPedido.CARPA)
                .estadoPedido(estado)
                .estadoCocina(EEstadoCocina.PREPARANDO)
                .cliente(cliente)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();
    }

    private static PagoPedidoLugarEntity pago(PedidoLugarEntity pedido, MetodoPago metodo, String paymentIdMp) {
        return PagoPedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .pedido(pedido)
                .monto(2500.0)
                .eestadoPago(EestadoPago.PAGADO)
                .metodoPago(metodo)
                .paymentIdMp(paymentIdMp)
                .preferenceIdMp(paymentIdMp == null ? null : "pref-1")
                .build();
    }
}
