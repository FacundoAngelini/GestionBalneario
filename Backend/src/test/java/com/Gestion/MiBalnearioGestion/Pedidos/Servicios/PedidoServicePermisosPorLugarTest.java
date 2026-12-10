package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Permisos por lugar del pedido: el mozo opera solo mesas, el repartidor solo carpas y
 * sombrillas, y cajero, gerente y admin todos los tipos.
 *
 * Sin base de datos: el repositorio y el mapper son objetos falsos (mocks). AlcancePedidos es el real,
 * porque es la regla que se prueba. El rol del usuario se pone a mano en el contexto de seguridad.
 */
@ExtendWith(MockitoExtension.class)
class PedidoServicePermisosPorLugarTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private PedidoMapper pedidoMapper;
    @Mock private IPagoPedidoGastronomicoService pagoPedidoGastronomicoService;
    @Spy private AlcancePedidos alcancePedidos = new AlcancePedidos();

    // Crea el servicio real y le pasa los objetos falsos de arriba (y el AlcancePedidos real)
    @InjectMocks private PedidoService pedidoService;

    private final UUID id = UUID.randomUUID();

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void mozoPuedeVerUnPedidoDeMesa() {
        // Prepara: usuario MOZO y un pedido de MESA que devuelve el repositorio falso
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity pedido = pedido(ETipoPedido.MESA);
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(pedido));
        // Ejecuta: busca el pedido (GET /pedidos/{id})
        assertDoesNotThrow(() -> pedidoService.buscarPorPublicId(id));
        // Verifica: llegó a armar la respuesta, o sea, no se le negó el acceso
        verify(pedidoMapper).convertToResponseDTO(pedido);
    }

    @ParameterizedTest
    @EnumSource(value = ETipoPedido.class, names = {"CARPA", "SOMBRILLA"})
    void mozoNoPuedeVerUnPedidoDeCarpaNiDeSombrilla(ETipoPedido tipo) {
        // Prepara: usuario MOZO y un pedido de carpa (y en la segunda corrida, de sombrilla)
        loguearComo("ROLE_MOZO");
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(pedido(tipo)));
        // Ejecuta y verifica: buscar el pedido lanza "acceso denegado" (403 en la API)
        assertThrows(AccessDeniedException.class, () -> pedidoService.buscarPorPublicId(id));
        // Verifica: nunca se armó la respuesta
        verify(pedidoMapper, never()).convertToResponseDTO(any());
    }

    @ParameterizedTest
    @EnumSource(value = ETipoPedido.class, names = {"CARPA", "SOMBRILLA"})
    void repartidorPuedeVerPedidosDeCarpaYSombrilla(ETipoPedido tipo) {
        // Prepara: usuario REPARTIDOR y un pedido de carpa (y después de sombrilla)
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(tipo);
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(pedido));
        // Ejecuta: busca el pedido, sin error
        assertDoesNotThrow(() -> pedidoService.buscarPorPublicId(id));
        // Verifica: se armó la respuesta
        verify(pedidoMapper).convertToResponseDTO(pedido);
    }

    @Test
    void repartidorNoPuedeVerUnPedidoDeMesa() {
        // Prepara: usuario REPARTIDOR y un pedido de MESA
        loguearComo("ROLE_REPARTIDOR");
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(pedido(ETipoPedido.MESA)));
        // Ejecuta y verifica: buscar el pedido lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class, () -> pedidoService.buscarPorPublicId(id));
        verify(pedidoMapper, never()).convertToResponseDTO(any());
    }

    /** Todas las combinaciones de rol (cajero, gerente, admin) y tipo de pedido (mesa, carpa, sombrilla). */
    static Stream<Arguments> rolesSinRestriccionPorTipo() {
        return Stream.of("ROLE_CAJERO", "ROLE_GERENTE", "ROLE_ADMIN")
                .flatMap(rol -> Stream.of(ETipoPedido.MESA, ETipoPedido.CARPA, ETipoPedido.SOMBRILLA)
                        .map(tipo -> Arguments.of(rol, tipo)));
    }

    @ParameterizedTest(name = "{0} ve un pedido de {1}")
    @MethodSource("rolesSinRestriccionPorTipo")
    void cajeroGerenteYAdminVenPedidosDeCualquierLugar(String rol, ETipoPedido tipo) {
        // Prepara: cada rol con cada tipo de pedido (9 corridas)
        loguearComo(rol);
        PedidoLugarEntity pedido = pedido(tipo);
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(pedido));
        // Ejecuta: busca el pedido, sin error
        assertDoesNotThrow(() -> pedidoService.buscarPorPublicId(id));
        // Verifica: se armó la respuesta
        verify(pedidoMapper).convertToResponseDTO(pedido);
    }

    @Test
    void mozoNoPuedeMarcarEntregadoUnPedidoDeCarpa() {
        // Prepara: usuario MOZO y un pedido de CARPA pagado y LISTO para entregar
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity pedido = pedido(ETipoPedido.CARPA);
        pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
        pedido.setEstadoCocina(EEstadoCocina.LISTO);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        // Ejecuta y verifica: marcarlo ENTREGADO lanza "acceso denegado" (403)
        assertThrows(AccessDeniedException.class,
                () -> pedidoService.cambiarEstadoCocina(id, EEstadoCocina.ENTREGADO));
        // Verifica: el estado de cocina no cambió y no se guardó nada
        assertEquals(EEstadoCocina.LISTO, pedido.getEstadoCocina());
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void repartidorNoCobraUnPedidoQueNoPagaAlEntregar() {
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(ETipoPedido.CARPA);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));

        assertThrows(AccessDeniedException.class, () -> pedidoService.cobrarEfectivo(id));
        assertThrows(AccessDeniedException.class, () -> pedidoService.cotizarEfectivo(id));
        verifyNoInteractions(pagoPedidoGastronomicoService);
    }

    @Test
    void repartidorCotizaUnPedidoQuePagaAlEntregar() {
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(ETipoPedido.SOMBRILLA);
        pedido.setPagaAlEntregar(true);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));

        pedidoService.cotizarEfectivo(id);

        verify(pagoPedidoGastronomicoService).cotizarEfectivo(pedido);
    }

    @Test
    void repartoNuncaIncluyePedidosDeMesa() {
        PedidoLugarEntity carpa = pedido(ETipoPedido.CARPA);
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA);
        when(pedidoRepository.findByEstadoCocinaAndEstadoPedidoNotOrderByFechaCreacionAsc(
                EEstadoCocina.LISTO, EEstadoPedido.CANCELADO)).thenReturn(List.of(mesa, carpa));

        pedidoService.listarReparto();

        verify(pedidoMapper).convertToResponseDTO(carpa);
        verify(pedidoMapper, never()).convertToResponseDTO(mesa);
    }

    // ---------- ayudas ----------

    /** Simula un usuario logueado con ese rol (lo mismo que deja el filtro JWT). */
    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }

    private PedidoLugarEntity pedido(ETipoPedido tipo) {
        return PedidoLugarEntity.builder()
                .publicId(id)
                .tipoPedido(tipo)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();
    }
}
