package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.DetallePedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Cuenta de mesa: con la cuenta cerrada, la mesa no acepta más productos.
 *
 * Sin base de datos: el repositorio y el servicio que crea las líneas del pedido son falsos.
 */
@ExtendWith(MockitoExtension.class)
class PedidoServiceCuentaMesaTest {

    @Mock private IPedidoRepository pedidoRepository;
    @Mock private IDetallePedidoService detallePedidoService;
    @Mock private DetallePedidoMapper detallePedidoMapper;
    @Spy private AlcancePedidos alcancePedidos = new AlcancePedidos();

    @InjectMocks private PedidoService pedidoService;

    private final UUID id = UUID.randomUUID();
    private final DetallePedidoRequest unProducto = new DetallePedidoRequest(1, UUID.randomUUID());

    @BeforeEach
    void loguearMozo() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("mozo-de-prueba", null,
                        List.of(new SimpleGrantedAuthority("ROLE_MOZO"))));
    }

    @AfterEach
    void limpiarUsuario() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unaMesaConLaCuentaCerradaNoAceptaMasProductos() {
        // Prepara: una mesa sin pagar con la cuenta cerrada (fechaCierreCuenta con valor)
        PedidoLugarEntity mesa = mesaSinPagar();
        mesa.setFechaCierreCuenta(LocalDateTime.now());
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(mesa));
        // Ejecuta y verifica: agregar un producto lanza un error de datos inválidos (400) que habla de la cuenta cerrada
        DatosInvalidoException error = assertThrows(DatosInvalidoException.class,
                () -> pedidoService.agregarDetalleAMesa(id, unProducto));
        assertTrue(error.getMessage().contains("cerrada"), "mensaje: " + error.getMessage());
        // Verifica: no se creó ninguna línea ni se guardó el pedido
        verify(detallePedidoService, never()).crearDetallePedido(any(), any());
        verify(pedidoRepository, never()).save(any());
        assertTrue(mesa.getDetallePedidos().isEmpty());
    }

    @Test
    void unaMesaConLaCuentaAbiertaSiAceptaProductos() {
        // Prepara: la misma mesa pero con la cuenta abierta; el servicio falso devuelve la línea creada.
        // Es la prueba de control: confirma que la anterior falla por la cuenta cerrada y no por otra cosa.
        PedidoLugarEntity mesa = mesaSinPagar();
        when(pedidoRepository.findByPublicId(id)).thenReturn(Optional.of(mesa));
        DetallePedidoEntity linea = DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(mesa).build();
        when(detallePedidoService.crearDetallePedido(unProducto, mesa)).thenReturn(linea);
        // Ejecuta: agrega el producto
        pedidoService.agregarDetalleAMesa(id, unProducto);
        // Verifica: la línea quedó en el pedido y el pedido se guardó
        assertEquals(List.of(linea), mesa.getDetallePedidos());
        verify(pedidoRepository).save(mesa);
    }

    private PedidoLugarEntity mesaSinPagar() {
        return PedidoLugarEntity.builder()
                .publicId(id)
                .tipoPedido(ETipoPedido.MESA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .detallePedidos(new ArrayList<>())
                .empleados(new ArrayList<>())
                .build();
    }
}
