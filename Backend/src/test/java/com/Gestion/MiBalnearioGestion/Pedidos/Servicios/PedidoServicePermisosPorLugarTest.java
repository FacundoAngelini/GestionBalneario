package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Pagos.Repository.IPagoRepository;
import com.Gestion.MiBalnearioGestion.Pagos.Servicios.Interfaces.IPagoPedidoGastronomicoService;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.PedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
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
import java.util.Arrays;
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
    @Mock private IPagoRepository pagoRepository;
    @Mock private EntityManager entityManager;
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

    // El cobro de este mismo caso está en PedidoServiceCobroEfectivoTest
    @Test
    void repartidorCotizaUnPedidoOnlineSinPagar() {
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(ETipoPedido.CARPA);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));

        pedidoService.cotizarEfectivo(id);

        verify(pagoPedidoGastronomicoService).cotizarEfectivo(pedido);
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

    // ---------- cancelar un pedido sin pagar ----------

    @ParameterizedTest
    @EnumSource(value = ETipoPedido.class, names = {"CARPA", "SOMBRILLA"})
    void repartidorNoCancelaUnPedidoOnlineSinPagar(ETipoPedido tipo) {
        loguearComo("ROLE_REPARTIDOR");
        verificarQueNoCancela(pedido(tipo));
    }

    @Test
    void repartidorNoCancelaUnPedidoQuePagaAlEntregar() {
        loguearComo("ROLE_REPARTIDOR");
        PedidoLugarEntity pedido = pedido(ETipoPedido.CARPA);
        pedido.setPagaAlEntregar(true);
        verificarQueNoCancela(pedido);
    }

    @Test
    void quienEsMozoYRepartidorCancelaMesasPeroNoPedidosDeCarpa() {
        // Como mozo pasa el permiso del endpoint: la regla del servicio es la que lo frena
        loguearComo("ROLE_MOZO", "ROLE_REPARTIDOR");
        verificarQueNoCancela(pedido(ETipoPedido.CARPA));
        verificarQueCancela(pedido(ETipoPedido.MESA));
    }

    @Test
    void mozoCancelaUnaMesa() {
        loguearComo("ROLE_MOZO");
        verificarQueCancela(pedido(ETipoPedido.MESA));
    }

    @ParameterizedTest(name = "{0} cancela un pedido de {1}")
    @MethodSource("rolesSinRestriccionPorTipo")
    void cajeroGerenteYAdminCancelanPedidosDeCualquierLugar(String rol, ETipoPedido tipo) {
        loguearComo(rol);
        verificarQueCancela(pedido(tipo));
    }

    @Test
    void elVencimientoAutomaticoSigueCancelandoPedidosOnline() {
        // Sin usuario en el contexto, como corre el scheduler
        verificarQueCancela(pedido(ETipoPedido.CARPA));
    }

    @Test
    void elClienteNoCancelaUnPedidoQueSePagoMientrasSeEsperabaElBloqueo() {
        // El control de permisos ya había cargado el pedido sin pagar: el bloqueo devuelve esa copia
        loguearComo("ROLE_CLIENTE");
        PedidoLugarEntity pedido = pedido(ETipoPedido.CARPA);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        // Al releerlo aparece el pago que confirmó el webhook
        doAnswer(inv -> {
            pedido.setEstadoPedido(EEstadoPedido.CONFIRMADO);
            return null;
        }).when(entityManager).refresh(pedido, LockModeType.PESSIMISTIC_WRITE);

        assertThrows(DatosInvalidoException.class, () -> pedidoService.cancelarPedido(id));

        assertEquals(EEstadoPedido.CONFIRMADO, pedido.getEstadoPedido());
        verify(pedidoRepository, never()).save(any());
        verifyNoInteractions(pagoRepository);
    }

    // ---------- ayudas ----------

    private void verificarQueNoCancela(PedidoLugarEntity pedido) {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        assertThrows(AccessDeniedException.class, () -> pedidoService.cancelarPedido(id));
        assertEquals(EEstadoPedido.PENDIENTE_PAGO, pedido.getEstadoPedido());
        verify(pedidoRepository, never()).save(pedido);
    }

    private void verificarQueCancela(PedidoLugarEntity pedido) {
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(pedido));
        assertDoesNotThrow(() -> pedidoService.cancelarPedido(id));
        assertEquals(EEstadoPedido.CANCELADO, pedido.getEstadoPedido());
        verify(pedidoRepository).save(pedido);
    }

    /** Simula un usuario logueado con esos roles (lo mismo que deja el filtro JWT). */
    private static void loguearComo(String... roles) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()));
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
