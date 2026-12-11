package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Common.MercadoPago.MercadoPagoService;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.ConfiguracionPagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.ITicketRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CotizacionEfectivoDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Cobro de pedidos (registrarCobro, usado por cobrar-efectivo, cobrar-mesa y el pedido para llevar):
 * un pedido se cobra una sola vez, y el descuento por efectivo sale solo de la configuración
 * (lo define el admin); quien cobra no lo elige.
 *
 * Sin base de datos: repositorios, configuración, Mercado Pago y notificador son falsos.
 */
@ExtendWith(MockitoExtension.class)
class PagoPedidoGastronomicoServiceTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private IPagoRepository pagoRepository;
    @Mock private ITicketRepository ticketRepository;
    @Mock private ConfiguracionPagoService configuracionPago;
    @Mock private MercadoPagoService mercadoPagoService;
    @Mock private Notificador notificador;

    @InjectMocks private PagoPedidoGastronomicoService pagoService;

    @Test
    void cobrarDosVecesElMismoPedidoDaError() {
        // Prepara: un pedido de carpa sin pagar con un producto de $1000, sin cliente (no hay mail)
        // y un descuento por efectivo configurado del 10 %. Los repositorios falsos devuelven lo que se guarda.
        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .tipoPedido(ETipoPedido.CARPA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .build();
        pedido.getDetallePedidos().add(DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(pedido).build());
        when(configuracionPago.obtener()).thenReturn(ConfiguracionPagoEntity.builder().descuentoEfectivo(10.0).build());
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));

        // Ejecuta: primer cobro en efectivo
        TicketEntity ticket = pagoService.registrarCobro(pedido, null, MetodoPago.EFECTIVO);

        // Verifica: el primer cobro funciona; el pedido queda CONFIRMADO y el ticket es de $900 (10 % menos)
        assertEquals(EEstadoPedido.CONFIRMADO, pedido.getEstadoPedido());
        assertEquals(900.0, ticket.getTotal());
        ArgumentCaptor<PagoEntity> pago = ArgumentCaptor.forClass(PagoEntity.class);
        verify(pagoRepository).save(pago.capture());
        assertEquals(EestadoPago.PAGADO, pago.getValue().getEestadoPago());

        // Ejecuta y verifica: el segundo cobro del mismo pedido lanza "ya está cobrado" (409 en la API)
        assertThrows(EntidadExistenteException.class,
                () -> pagoService.registrarCobro(pedido, null, MetodoPago.EFECTIVO));

        // Verifica: en total se guardó un solo pago y un solo ticket
        verify(pagoRepository, times(1)).save(any());
        verify(ticketRepository, times(1)).save(any());
    }

    @Test
    void elDescuentoEnEfectivoSaleSoloDeLaConfiguracion() {
        // Prepara: un pedido de $1000 y un descuento configurado del 15 %.
        // registrarCobro no recibe ningún porcentaje: el único lugar de donde puede salir es la configuración.
        PedidoLugarEntity pedido = pedidoDeCarpaDe1000();
        when(configuracionPago.obtener()).thenReturn(ConfiguracionPagoEntity.builder().descuentoEfectivo(15.0).build());
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));

        // Ejecuta: cobra en efectivo
        TicketEntity ticket = pagoService.registrarCobro(pedido, null, MetodoPago.EFECTIVO);

        // Verifica: el ticket es de $850 y el pago guarda el 15 % de la configuración
        assertEquals(850.0, ticket.getTotal());
        ArgumentCaptor<PagoEntity> pago = ArgumentCaptor.forClass(PagoEntity.class);
        verify(pagoRepository).save(pago.capture());
        assertEquals(15.0, pago.getValue().getDescuento());
        assertEquals(850.0, pago.getValue().getMonto());
        verify(configuracionPago).obtener();
    }

    @Test
    void conMercadoPagoNoSeAplicaDescuento() {
        // Prepara: el mismo pedido de $1000; hay un descuento por efectivo configurado, pero se cobra con el posnet
        PedidoLugarEntity pedido = pedidoDeCarpaDe1000();
        lenient().when(configuracionPago.obtener()).thenReturn(ConfiguracionPagoEntity.builder().descuentoEfectivo(15.0).build());
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));
        when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(guardado -> guardado.getArgument(0));

        // Ejecuta: cobra con MERCADO_PAGO
        TicketEntity ticket = pagoService.registrarCobro(pedido, null, MetodoPago.MERCADO_PAGO);

        // Verifica: se cobra el total, sin descuento, y ni siquiera se consulta la configuración
        assertEquals(1000.0, ticket.getTotal());
        ArgumentCaptor<PagoEntity> pago = ArgumentCaptor.forClass(PagoEntity.class);
        verify(pagoRepository).save(pago.capture());
        assertEquals(0.0, pago.getValue().getDescuento());
        verify(configuracionPago, never()).obtener();
    }

    @Test
    void cotizaSubtotalDescuentoYTotalUsandoLaConfiguracionDelServidor() {
        PedidoLugarEntity pedido = pedidoDeCarpaDe1000();
        when(configuracionPago.obtener()).thenReturn(ConfiguracionPagoEntity.builder().descuentoEfectivo(15.0).build());

        CotizacionEfectivoDTO cotizacion = pagoService.cotizarEfectivo(pedido);

        assertEquals(1000.0, cotizacion.subtotal());
        assertEquals(15.0, cotizacion.descuentoPorcentaje());
        assertEquals(150.0, cotizacion.descuentoMonto());
        assertEquals(850.0, cotizacion.total());
        verify(configuracionPago).obtener();
    }

    @Test
    void noCotizaUnaCuentaDeMesaAbierta() {
        PedidoLugarEntity pedido = pedidoDeCarpaDe1000();
        pedido.setTipoPedido(ETipoPedido.MESA);

        assertThrows(ConflictoEstadoException.class, () -> pagoService.cotizarEfectivo(pedido));
        verify(configuracionPago, never()).obtener();
    }

    /** Pedido de carpa sin pagar, sin cliente (no hay mail), con un producto de $1000. */
    private static PedidoLugarEntity pedidoDeCarpaDe1000() {
        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .tipoPedido(ETipoPedido.CARPA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .build();
        pedido.getDetallePedidos().add(DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(pedido).build());
        return pedido;
    }
}
