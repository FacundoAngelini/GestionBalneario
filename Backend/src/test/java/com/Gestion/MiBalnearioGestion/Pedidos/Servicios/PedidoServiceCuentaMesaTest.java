package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.EstadoMesaDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.DetallePedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Mappers.PedidoMapper;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.MesaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.MesaRepositorio;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;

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
    @Mock private MesaRepositorio mesaRepository;
    @Mock private IDetallePedidoService detallePedidoService;
    @Mock private DetallePedidoMapper detallePedidoMapper;
    @Mock private PedidoMapper pedidoMapper;
    @Mock private EmpleadosRepositorio empleadosRepositorio;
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
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));
        // Ejecuta y verifica: agregar un producto lanza un error de datos inválidos (400) que habla de la cuenta cerrada
        ConflictoEstadoException error = assertThrows(ConflictoEstadoException.class,
                () -> pedidoService.agregarDetalleAMesa(id, unProducto));
        assertTrue(error.getMessage().contains("cerrada"), "mensaje: " + error.getMessage());
        // Verifica: no se creó ninguna línea ni se guardó el pedido
        verify(detallePedidoService, never()).crearDetallePedido(any(), any());
        verify(pedidoRepository, never()).save(any());
        assertTrue(mesa.getDetallePedidos().isEmpty());
    }

    @Test
    void liberarMesaCancelaUnaCuentaSinProductosPeroRechazaUnaConProductos() {
        PedidoLugarEntity vacia = mesaSinPagar();
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(vacia));

        pedidoService.liberarMesa(id);

        assertEquals(EEstadoPedido.CANCELADO, vacia.getEstadoPedido());
        verify(pedidoRepository).save(vacia);

        PedidoLugarEntity conProductos = mesaSinPagar();
        conProductos.getDetallePedidos().add(DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(conProductos).build());
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(conProductos));

        assertThrows(ConflictoEstadoException.class, () -> pedidoService.liberarMesa(id));
        assertEquals(EEstadoPedido.PENDIENTE_PAGO, conProductos.getEstadoPedido());
    }

    @Test
    void unaMesaConLaCuentaAbiertaSiAceptaProductos() {
        // Prepara: la misma mesa pero con la cuenta abierta; el servicio falso devuelve la línea creada.
        // Es la prueba de control: confirma que la anterior falla por la cuenta cerrada y no por otra cosa.
        PedidoLugarEntity mesa = mesaSinPagar();
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));
        DetallePedidoEntity linea = DetallePedidoEntity.builder().cantidad(1).precio(1000.0).pedido(mesa).build();
        when(detallePedidoService.crearDetallePedido(unProducto, mesa)).thenReturn(linea);
        // Ejecuta: agrega el producto
        pedidoService.agregarDetalleAMesa(id, unProducto);
        // Verifica: la línea quedó en el pedido y el pedido se guardó
        assertEquals(List.of(linea), mesa.getDetallePedidos());
        verify(pedidoRepository).save(mesa);
    }

    @ParameterizedTest
    @EnumSource(value = EEstadoPedido.class, names = {"CONFIRMADO", "CANCELADO"})
    void unaCuentaCobradaOCanceladaNoAdmiteCambios(EEstadoPedido estado) {
        // Al conseguir el bloqueo, el cobro (o la cancelación) que lo tenía ya había terminado
        PedidoLugarEntity mesa = mesaSinPagar();
        linea(mesa, EEstadoCocina.ENTREGADO);
        mesa.setFechaCierreCuenta(LocalDateTime.now());
        mesa.setEstadoPedido(estado);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));

        assertThrows(ConflictoEstadoException.class, () -> pedidoService.agregarDetalleAMesa(id, unProducto));
        assertThrows(ConflictoEstadoException.class, () -> pedidoService.cerrarCuentaMesa(id));
        assertThrows(ConflictoEstadoException.class, () -> pedidoService.reabrirCuentaMesa(id));

        assertEquals(estado, mesa.getEstadoPedido());
        assertTrue(mesa.isCuentaCerrada());
        verify(pedidoRepository, times(3)).bloquearPorPublicId(id);
        verify(pedidoRepository, never()).findByPublicId(any());
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void cerrarYReabrirLeenElPedidoConBloqueo() {
        PedidoLugarEntity mesa = mesaSinPagar();
        linea(mesa, EEstadoCocina.ENTREGADO);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));

        pedidoService.cerrarCuentaMesa(id);
        assertTrue(mesa.isCuentaCerrada());
        pedidoService.reabrirCuentaMesa(id);
        assertFalse(mesa.isCuentaCerrada());

        verify(pedidoRepository, times(2)).bloquearPorPublicId(id);
        verify(pedidoRepository, never()).findByPublicId(any());
    }

    @Test
    void agregarUnProductoSoloMandaACocinaElNuevo() {
        // Una mesa con una línea vieja (sin estado propio) ya entregada y otra lista sin llevar
        PedidoLugarEntity mesa = mesaSinPagar();
        mesa.setEstadoCocina(EEstadoCocina.ENTREGADO);
        DetallePedidoEntity vieja = linea(mesa, null);
        DetallePedidoEntity lista = linea(mesa, EEstadoCocina.LISTO);
        DetallePedidoEntity nueva = DetallePedidoEntity.builder()
                .cantidad(1).precio(1000.0).pedido(mesa).estadoCocina(EEstadoCocina.PENDIENTE).build();
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));
        when(detallePedidoService.crearDetallePedido(unProducto, mesa)).thenReturn(nueva);

        pedidoService.agregarDetalleAMesa(id, unProducto);

        assertEquals(EEstadoCocina.ENTREGADO, vieja.getEstadoCocina());
        assertEquals(EEstadoCocina.LISTO, lista.getEstadoCocina());
        assertEquals(EEstadoCocina.PENDIENTE, nueva.getEstadoCocina());
        assertEquals(EEstadoCocina.PENDIENTE, mesa.getEstadoCocina());
    }

    @Test
    void cadaPasoDeCocinaMueveSoloLosProductosDelPasoAnterior() {
        PedidoLugarEntity mesa = mesaSinPagar();
        mesa.setEstadoCocina(EEstadoCocina.PENDIENTE);
        DetallePedidoEntity entregada = linea(mesa, EEstadoCocina.ENTREGADO);
        DetallePedidoEntity preparando = linea(mesa, EEstadoCocina.PREPARANDO);
        DetallePedidoEntity pendiente = linea(mesa, EEstadoCocina.PENDIENTE);
        when(pedidoRepository.bloquearPorPublicId(id)).thenReturn(Optional.of(mesa));

        pedidoService.cambiarEstadoCocina(id, EEstadoCocina.LISTO);

        assertEquals(EEstadoCocina.LISTO, preparando.getEstadoCocina());
        assertEquals(EEstadoCocina.PENDIENTE, pendiente.getEstadoCocina());
        assertEquals(EEstadoCocina.ENTREGADO, entregada.getEstadoCocina());
        assertEquals(EEstadoCocina.PENDIENTE, mesa.getEstadoCocina());

        // El mozo lleva lo listo aunque quede algo sin preparar
        pedidoService.cambiarEstadoCocina(id, EEstadoCocina.ENTREGADO);
        assertEquals(EEstadoCocina.ENTREGADO, preparando.getEstadoCocina());
        assertEquals(EEstadoCocina.PENDIENTE, pendiente.getEstadoCocina());

        // Ya no queda nada en preparación: no hay qué marcar listo
        assertThrows(ConflictoEstadoException.class, () -> pedidoService.cambiarEstadoCocina(id, EEstadoCocina.LISTO));
    }

    @Test
    void entregadosDeHoyIncluyeSoloPedidosConAlgoEntregado() {
        PedidoLugarEntity conEntregado = mesaSinPagar();
        linea(conEntregado, EEstadoCocina.ENTREGADO);
        linea(conEntregado, EEstadoCocina.PENDIENTE);
        PedidoLugarEntity sinEntregar = mesaSinPagar();
        linea(sinEntregar, EEstadoCocina.LISTO);
        // El mozo ve mesas, no las carpas entregadas por el repartidor
        PedidoLugarEntity carpa = mesaSinPagar();
        carpa.setTipoPedido(ETipoPedido.CARPA);
        linea(carpa, EEstadoCocina.ENTREGADO);
        when(pedidoRepository.findByFechaPedidoAndEstadoPedidoNotOrderByFechaCreacionDesc(
                LocalDate.now(), EEstadoPedido.CANCELADO)).thenReturn(List.of(conEntregado, sinEntregar, carpa));

        assertEquals(1, pedidoService.listarEntregadosDeHoy().size());
        verify(pedidoMapper).convertToResponseDTO(conEntregado);
    }

    @Test
    void listaParaEntregarSoloMesasConAlgunProductoListo() {
        PedidoLugarEntity vacia = mesaSinPagar();
        PedidoLugarEntity soloPendiente = mesaSinPagar();
        linea(soloPendiente, EEstadoCocina.PENDIENTE);
        PedidoLugarEntity conAlgoListo = mesaSinPagar();
        linea(conAlgoListo, EEstadoCocina.PENDIENTE);
        linea(conAlgoListo, EEstadoCocina.LISTO);
        when(pedidoRepository.findByTipoPedidoAndEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
                ETipoPedido.MESA, List.of(EEstadoCocina.PENDIENTE, EEstadoCocina.PREPARANDO, EEstadoCocina.LISTO),
                EEstadoPedido.CANCELADO)).thenReturn(List.of(vacia, soloPendiente, conAlgoListo));

        assertEquals(1, pedidoService.listarPedidosMesaListos().size());
        verify(pedidoMapper).convertToResponseDTO(conAlgoListo);
    }

    @Test
    void abrirCuentaBloqueaLaMesaYPermiteEmpezarSinProductos() {
        UUID mesaId = UUID.randomUUID();
        MesaEntity mesa = MesaEntity.builder().id(12L).publicId(mesaId).numero(12).build();
        when(mesaRepository.bloquearPorPublicId(mesaId)).thenReturn(Optional.of(mesa));
        when(pedidoRepository.findPedidosDeMesa(12, ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO))
                .thenReturn(List.of());
        when(pedidoRepository.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        when(pedidoMapper.convertToResponseDTO(any())).thenReturn(new PedidoResponse());

        pedidoService.abrirCuentaMesa(mesaId);

        verify(mesaRepository).bloquearPorPublicId(mesaId);
        assertTrue(pedidoCapturado().getDetallePedidos().isEmpty());
    }

    @Test
    void noAbreUnaSegundaCuentaPendienteParaLaMismaMesa() {
        UUID mesaId = UUID.randomUUID();
        MesaEntity mesa = MesaEntity.builder().id(12L).publicId(mesaId).numero(12).build();
        when(mesaRepository.bloquearPorPublicId(mesaId)).thenReturn(Optional.of(mesa));
        when(pedidoRepository.findPedidosDeMesa(12, ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO))
                .thenReturn(List.of(mesaSinPagar()));

        assertThrows(ConflictoEstadoException.class, () -> pedidoService.abrirCuentaMesa(mesaId));
        verify(pedidoRepository, never()).save(any());
    }

    @Test
    void estadoMesasSoloIncluyeLosNumerosDelUnoAlCincuenta() {
        UUID mesaId = UUID.randomUUID();
        UUID pedidoId = UUID.randomUUID();
        MesaEntity mesa12 = MesaEntity.builder().id(12L).publicId(mesaId).numero(12).build();
        MesaEntity mesa51 = MesaEntity.builder().id(51L).publicId(UUID.randomUUID()).numero(51).build();
        PedidoLugarEntity cuenta = PedidoLugarEntity.builder()
                .publicId(pedidoId)
                .pedido(mesa12)
                .tipoPedido(ETipoPedido.MESA)
                .estadoPedido(EEstadoPedido.PENDIENTE_PAGO)
                .fechaCierreCuenta(LocalDateTime.now())
                .build();
        when(pedidoRepository.findByTipoPedidoAndEstadoPedidoOrderByFechaCreacionDesc(
                ETipoPedido.MESA, EEstadoPedido.PENDIENTE_PAGO)).thenReturn(List.of(cuenta));
        when(mesaRepository.findAll(Sort.by("numero"))).thenReturn(List.of(mesa12, mesa51));

        List<EstadoMesaDTO> estados = pedidoService.listarEstadoMesas();

        assertEquals(1, estados.size());
        assertEquals(12, estados.get(0).numero());
        assertEquals(pedidoId, estados.get(0).cuentaPublicId());
        assertTrue(estados.get(0).cuentaCerrada());
    }

    private PedidoLugarEntity pedidoCapturado() {
        org.mockito.ArgumentCaptor<PedidoLugarEntity> pedido = org.mockito.ArgumentCaptor.forClass(PedidoLugarEntity.class);
        verify(pedidoRepository, atLeastOnce()).save(pedido.capture());
        return pedido.getValue();
    }

    /** Agrega al pedido una línea de $1000 en ese estado de cocina (null: línea vieja, sin estado propio). */
    private static DetallePedidoEntity linea(PedidoLugarEntity pedido, EEstadoCocina estado) {
        DetallePedidoEntity linea = DetallePedidoEntity.builder()
                .cantidad(1).precio(1000.0).pedido(pedido).estadoCocina(estado).build();
        pedido.getDetallePedidos().add(linea);
        return linea;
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
