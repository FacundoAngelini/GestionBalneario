package com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces;

import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoPresencialResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CotizacionEfectivoDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.EstadoMesaDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoLugarDTO;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.TicketPedidoDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface IPedidoService {
    PedidoResponse buscarPorPublicId(UUID publicId);
    List<PedidoResponse> buscarTodos(ETipoPedido tipoPedido, EEstadoPedido estadoPedido, LocalDate fecha);
    PedidoResponse crearPedidoMesa(PedidoLugarDTO dto);
    PedidoResponse abrirCuentaMesa(UUID mesaPublicId);
    DetallePedidoResponse agregarDetalleAMesa(UUID pedidoPublicId, DetallePedidoRequest request);
    void cancelarPedido(UUID publicId);
    void cancelarPedidoPagadoConReembolso(UUID pedidoPublicId, String motivo);
    PedidoResponse crearPedidoLugarOnline(PedidoLugarDTO dto);
    // Pedido para llevar del cajero: paga ahora o paga al entregar
    PedidoPresencialResponse crearPedidoLugarPresencial(PedidoLugarDTO dto);
    PedidoResponse cambiarEstadoCocina(UUID publicId, EEstadoCocina nuevo);
    List<PedidoResponse> listarCocina();
    List<PedidoResponse> listarEntregadosDeHoy();
    List<PedidoResponse> listarPedidosMesaListos();
    List<EstadoMesaDTO> listarEstadoMesas();
    List<PedidoResponse> listarReparto();
    // Cuenta de mesa
    PedidoResponse buscarCuentaDeMesa(int numeroMesa);
    PedidoResponse cerrarCuentaMesa(UUID pedidoPublicId);
    void liberarMesa(UUID pedidoPublicId);
    PedidoResponse reabrirCuentaMesa(UUID pedidoPublicId);
    List<PedidoResponse> historialDeMesa(int numeroMesa, LocalDate fecha);
    List<PedidoResponse> listarDelCliente();
    TicketPedidoDTO cobrarMesa(UUID pedidoPublicId, MetodoPago metodoPago);
    // Cobro en efectivo de cualquier pedido
    TicketPedidoDTO cobrarEfectivo(UUID pedidoPublicId);
    // Cobro con el posnet de Mercado Pago de cualquier pedido, sin descuento
    TicketPedidoDTO cobrarPosnet(UUID pedidoPublicId);
    CotizacionEfectivoDTO cotizarEfectivo(UUID pedidoPublicId);
    TicketPedidoDTO ticketDePedido(UUID pedidoPublicId);
}
