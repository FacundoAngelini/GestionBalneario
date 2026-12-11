package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.TicketEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.TicketPedidoDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.PedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Cobro en efectivo de pedidos (POST /pedidos/{id}/cobrar-efectivo), según el lugar del pedido:
 * el mozo cobra mesas, el repartidor carpas y sombrillas, y cajero, gerente y admin cualquiera.
 *
 * Sin base de datos: repositorio, mapper y servicio de pago son falsos. Acá se prueba quién puede
 * cobrar; el cobro en sí (descuento, doble cobro) está en PagoPedidoGastronomicoServiceTest.
 */
@ExtendWith(MockitoExtension.class)
class PedidoServiceCobroEfectivoTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private PedidoMapper pedidoMapper;
    @Mock private IPagoPedidoGastronomicoService pagoService;
    @Mock private EmpleadosRepositorio empleadosRepositorio; // busca al empleado del token; vacío = admin
    @Spy private AlcancePedidos alcancePedidos = new AlcancePedidos();

    @InjectMocks private PedidoService pedidoService;

    private final UUID id = UUID.randomUUID();

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void mozoCobraEnEfectivoUnPedidoDeMesa() {
        // Prepara: usuario MOZO y una mesa con la cuenta cerrada, lista para cobrar
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity pedido = pedido(ETipoPedido.MESA);
        pedido.setFechaCierreCuenta(LocalDateTime.now());
        prepararCobroExitoso(pedido);
        // Ejecuta: cobra en efectivo
        TicketPedidoDTO ticket = pedidoService.cobrarEfectivo(id);
        // Verifica: se registró el cobro en EFECTIVO y volvió el ticket
        verify(pagoService).registrarCobro(eq(pedido), any(), eq(MetodoPago.EFECTIVO));
        assertEquals(900.0, ticket.total());
    }

    @Test
    void mozoNoPuedeCobrarUnPedidoDeCarpa() {
        // Prepara: usuario MOZO y un pedido de CARPA
        loguearComo("ROLE_MOZO");
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido(ETipoPedido.CARPA)));
        // Ejecuta y verifica: cobrar lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> pedidoService.cobrarEfectivo(id));
        // Verifica: nunca se llegó a registrar el cobro
        verify(pagoService, never()).registrarCobro(any(), any(), any());
    }

    @ParameterizedTest
    @EnumSource(value = ETipoPedido.class, names = {"CARPA", "SOMBRILLA"})
    void repartidorCobraEnEfectivoPedidosDeCarpaYSombrilla(ETipoPedido tipo) {
        // Prepara: usuario REPARTIDOR y un pedido de carpa (y después de sombrilla)
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(tipo);
        prepararCobroExitoso(pedido);
        // Ejecuta: cobra en efectivo
        pedidoService.cobrarEfectivo(id);
        // Verifica: se registró el cobro en EFECTIVO
        verify(pagoService).registrarCobro(eq(pedido), any(), eq(MetodoPago.EFECTIVO));
    }

    @Test
    void repartidorNoPuedeCobrarUnPedidoDeMesa() {
        // Prepara: usuario REPARTIDOR y un pedido de MESA
        loguearComo("ROLE_REPARTIDOR");
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido(ETipoPedido.MESA)));
        // Ejecuta y verifica: cobrar lanza "acceso denegado" (403) y no se cobra
        assertThrows(AccessDeniedException.class, () -> pedidoService.cobrarEfectivo(id));
        verify(pagoService, never()).registrarCobro(any(), any(), any());
    }

    @Test
    void repartidorCobraConPosnetUnaCarpaPeroNoUnaMesa() {
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity carpa = pedido(ETipoPedido.CARPA);
        prepararCobroExitoso(carpa, MetodoPago.MERCADO_PAGO);
        pedidoService.cobrarPosnet(id);
        verify(pagoService).registrarCobro(eq(carpa), any(), eq(MetodoPago.MERCADO_PAGO));

        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido(ETipoPedido.MESA)));
        assertThrows(AccessDeniedException.class, () -> pedidoService.cobrarPosnet(id));
        verifyNoMoreInteractions(pagoService);
    }

    /** Todas las combinaciones de rol (cajero, gerente, admin) y tipo de pedido (mesa, carpa, sombrilla). */
    static Stream<Arguments> rolesSinRestriccionPorTipo() {
        return Stream.of("ROLE_CAJERO", "ROLE_GERENTE", "ROLE_ADMIN")
                .flatMap(rol -> Stream.of(ETipoPedido.MESA, ETipoPedido.CARPA, ETipoPedido.SOMBRILLA)
                        .map(tipo -> Arguments.of(rol, tipo)));
    }

    @ParameterizedTest(name = "{0} cobra un pedido de {1}")
    @MethodSource("rolesSinRestriccionPorTipo")
    void cajeroGerenteYAdminCobranPedidosDeCualquierLugar(String rol, ETipoPedido tipo) {
        // Prepara: cada rol con cada tipo de pedido (9 corridas); las mesas con la cuenta cerrada
        loguearComo(rol);
        PedidoLugarEntity pedido = pedido(tipo);
        if (tipo == ETipoPedido.MESA) pedido.setFechaCierreCuenta(LocalDateTime.now());
        prepararCobroExitoso(pedido);
        // Ejecuta: cobra en efectivo
        pedidoService.cobrarEfectivo(id);
        // Verifica: se registró el cobro en EFECTIVO
        verify(pagoService).registrarCobro(eq(pedido), any(), eq(MetodoPago.EFECTIVO));
    }

    // ---------- ayudas ----------

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }

    /** Pedido pendiente de pago con un producto de $1000. */
    private PedidoLugarEntity pedido(ETipoPedido tipo) {
        PedidoLugarEntity pedido = PedidoLugarEntity.builder()
                .publicId(id)
                .tipoPedido(tipo)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();
        pedido.getDetallePedidos().add(DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(pedido).build());
        return pedido;
    }

    /** El repositorio devuelve el pedido y el servicio de pago contesta con un ticket de $900 (10 % de descuento). */
    private void prepararCobroExitoso(PedidoLugarEntity pedido) {
        prepararCobroExitoso(pedido, MetodoPago.EFECTIVO);
    }

    private void prepararCobroExitoso(PedidoLugarEntity pedido, MetodoPago metodo) {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        PagoPedidoLugarEntity pago = PagoPedidoLugarEntity.builder()
                .metodoPago(metodo).descuento(10.0).monto(900.0).build();
        TicketEntity ticket = TicketEntity.builder()
                .publicId(UUID.randomUUID()).total(900.0).pagoEntity(pago).build();
        when(pagoService.registrarCobro(eq(pedido), any(), eq(metodo))).thenReturn(ticket);
        when(pedidoMapper.convertToResponseDTO(pedido)).thenReturn(new PedidoResponse());
    }
}
