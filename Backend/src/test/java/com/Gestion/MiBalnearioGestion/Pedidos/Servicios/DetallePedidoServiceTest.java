package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IDetallePedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Quitar productos (DELETE /pedidos/detalles/{id}): solo de una mesa sin cobrar y con la cuenta
 * abierta. Carpa y sombrilla no se editan: se cancelan y se cargan de nuevo.
 *
 * Sin base de datos: el repositorio de líneas es falso. AlcancePedidos es el real.
 */
@ExtendWith(MockitoExtension.class)
class DetallePedidoServiceTest {

    @Mock private IDetallePedidoRepository detallePedidoRepository;
    @Mock private IPedidoRepository pedidoRepository;
    @Spy private AlcancePedidos alcancePedidos = new AlcancePedidos();

    @InjectMocks private DetallePedidoService detallePedidoService;

    private final UUID idLinea = UUID.randomUUID();

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @EnumSource(value = ETipoPedido.class, names = {"CARPA", "SOMBRILLA"})
    void noSeQuitanProductosDeUnPedidoDeCarpaNiDeSombrilla(ETipoPedido tipo) {
        // Prepara: usuario CAJERO y una línea de un pedido de carpa (y después de sombrilla) sin pagar
        loguearComo("ROLE_CAJERO");
        PedidoLugarEntity pedido = pedido(tipo, EEstadoPedido.PENDIENTE_PAGO);
        DetallePedidoEntity linea = lineaDe(pedido);
        // Ejecuta y verifica: quitarla da un error de datos (400) que dice que solo se editan las mesas
        DatosInvalidoException error = assertThrows(DatosInvalidoException.class,
                () -> detallePedidoService.eliminarDetalle(idLinea));
        assertTrue(error.getMessage().contains("mesa"), "mensaje: " + error.getMessage());
        // Verifica: no se borró nada y la línea sigue en el pedido
        verify(detallePedidoRepository, never()).delete(any());
        assertTrue(pedido.getDetallePedidos().contains(linea));
    }

    @Test
    void noSeQuitanProductosDeUnaMesaConLaCuentaCerrada() {
        // Prepara: usuario MOZO y una línea de una mesa sin cobrar con la cuenta cerrada
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO);
        mesa.setFechaCierreCuenta(LocalDateTime.now());
        lineaDe(mesa);
        // Ejecuta y verifica: quitarla da un error de datos (400) por la cuenta cerrada
        ConflictoEstadoException error = assertThrows(ConflictoEstadoException.class,
                () -> detallePedidoService.eliminarDetalle(idLinea));
        assertTrue(error.getMessage().contains("cerrada"), "mensaje: " + error.getMessage());
        // Verifica: no se borró nada
        verify(detallePedidoRepository, never()).delete(any());
    }

    @ParameterizedTest
    @EnumSource(value = EEstadoPedido.class, names = {"CONFIRMADO", "CANCELADO"})
    void noSeQuitanProductosDeUnaMesaCobradaOCancelada(EEstadoPedido estado) {
        // Prepara: usuario MOZO y una línea de una mesa cobrada (y después cancelada), con la cuenta abierta
        loguearComo("ROLE_MOZO");
        lineaDe(pedido(ETipoPedido.MESA, estado));
        // Ejecuta y verifica: quitarla da un error de datos (400)
        assertThrows(ConflictoEstadoException.class, () -> detallePedidoService.eliminarDetalle(idLinea));
        // Verifica: no se borró nada
        verify(detallePedidoRepository, never()).delete(any());
    }

    @Test
    void unaMesaSinCobrarYConLaCuentaAbiertaPermiteQuitarProductos() {
        // Prepara: usuario CAJERO y una línea de una mesa sin cobrar con la cuenta abierta
        loguearComo("ROLE_CAJERO");
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO);
        DetallePedidoEntity linea = lineaDe(mesa);
        // Ejecuta: quita la línea
        detallePedidoService.eliminarDetalle(idLinea);
        // Verifica: se borró de la base (falsa) y salió del pedido
        verify(detallePedidoRepository).delete(linea);
        assertFalse(mesa.getDetallePedidos().contains(linea));
    }

    @Test
    void alQuitarElProductoPendienteElPedidoNoQuedaTrabadoEnCocina() {
        // Prepara: una mesa con un producto ya entregado y otro pendiente, que es el que se quita
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO);
        mesa.setEstadoCocina(EEstadoCocina.PENDIENTE);
        mesa.getDetallePedidos().add(DetallePedidoEntity.builder()
                .cantidad(1).precio(1000.0).pedido(mesa).estadoCocina(EEstadoCocina.ENTREGADO).build());
        lineaDe(mesa).setEstadoCocina(EEstadoCocina.PENDIENTE);
        // Ejecuta: quita el pendiente
        detallePedidoService.eliminarDetalle(idLinea);
        // Verifica: el pedido vuelve a figurar entregado
        assertEquals(EEstadoCocina.ENTREGADO, mesa.getEstadoCocina());
    }

    @Test
    void repartidorNoPuedeQuitarProductosDeUnaMesa() {
        // Prepara: usuario REPARTIDOR y una línea de una mesa sin cobrar con la cuenta abierta
        loguearComo("ROLE_REPARTIDOR");
        lineaDe(pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO));
        // Ejecuta y verifica: quitarla lanza "acceso denegado" (403): las mesas no son de su lugar
        assertThrows(AccessDeniedException.class, () -> detallePedidoService.eliminarDetalle(idLinea));
        // Verifica: no se borró nada
        verify(detallePedidoRepository, never()).delete(any());
    }

    @Test
    void quitarUnProductoBloqueaElPedidoSinHaberloLeidoAntes() throws Exception {
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO);
        lineaDe(mesa);

        detallePedidoService.eliminarDetalle(idLinea);

        verify(pedidoRepository).bloquearPorPublicId(mesa.getPublicId());
        // Leer la línea o el pedido antes dejaría una copia vieja en memoria, y el bloqueo devolvería esa copia
        verify(detallePedidoRepository, never()).findByPublicId(any());
        verify(pedidoRepository, never()).findByPublicId(any());
        assertEquals(Isolation.READ_COMMITTED, DetallePedidoService.class.getMethod("eliminarDetalle", UUID.class)
                .getAnnotation(Transactional.class).isolation());
    }

    @Test
    void siOtraPersonaYaQuitoElProductoDaNoEncontrado() {
        // Prepara: la línea existía al buscar su pedido, pero ya no está al conseguir el bloqueo
        loguearComo("ROLE_MOZO");
        PedidoLugarEntity mesa = pedido(ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO);
        lineaDe(mesa);
        mesa.getDetallePedidos().clear();

        assertThrows(EntidadNoEncontradaException.class, () -> detallePedidoService.eliminarDetalle(idLinea));
        verify(detallePedidoRepository, never()).delete(any());
    }

    // ---------- ayudas ----------

    private static void loguearComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("usuario-de-prueba", null,
                        List.of(new SimpleGrantedAuthority(rol))));
    }

    private static PedidoLugarEntity pedido(ETipoPedido tipo, EEstadoPedido estado) {
        return PedidoLugarEntity.builder()
                .publicId(UUID.randomUUID())
                .tipoPedido(tipo)
                .estadoPedido(estado)
                .detallePedidos(new ArrayList<>())
                .build();
    }

    /** Agrega una línea de $1000 al pedido y hace que el repositorio falso la devuelva por su id. */
    private DetallePedidoEntity lineaDe(PedidoLugarEntity pedido) {
        DetallePedidoEntity linea = DetallePedidoEntity.builder()
                .publicId(idLinea).cantidad(1).precio(1000.0).pedido(pedido).build();
        pedido.getDetallePedidos().add(linea);
        when(detallePedidoRepository.buscarPedidoDeLaLinea(idLinea)).thenReturn(Optional.of(pedido.getPublicId()));
        when(pedidoRepository.bloquearPorPublicId(pedido.getPublicId())).thenReturn(Optional.of(pedido));
        return linea;
    }
}
