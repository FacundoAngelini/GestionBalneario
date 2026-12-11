package com.Gestion.MiBalnearioGestion.Pedidos.Mappers;

import com.Gestion.MiBalnearioGestion.Common.Configuracion.IMapperDual;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.PedidoResponse;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.MesaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.SombrillaEntity;
import org.hibernate.Hibernate;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PedidoMapper implements IMapperDual<PedidoEntity, PedidoRequest, PedidoResponse> {

    @Override
    public PedidoRequest convertToDTO(PedidoEntity entity) {
        if (entity == null) return null;
        return PedidoRequest.builder()
                .tipoPedido(entity.getTipoPedido())
                .build();
    }

    @Override
    public PedidoEntity convertToEntity(PedidoRequest dto, Class<PedidoEntity> entityClass) {
        throw new UnsupportedOperationException("Las entities se construyen directamente en el service."); //esto nunca deberia llegar, si llega es que hicimos algo mal
    }

    public void updateEntityFromDTO(PedidoRequest dto, PedidoEntity entity) {
        if (dto == null || entity == null) return;
        entity.setTipoPedido(dto.getTipoPedido());
    }

    @Override
    public PedidoResponse convertToResponseDTO(PedidoEntity entity) {
        if (entity == null) return null;

        return PedidoResponse.builder()
                .publicId(entity.getPublicId())
                .fechaPedido(entity.getFechaPedido())
                .fechaCreacion(entity.getFechaCreacion())
                .vencimientoPago(vencimientoPagoDe(entity))
                .tipoPedido(entity.getTipoPedido())
                .estadoPedido(entity.getEstadoPedido())
                .detalles(mapearDetalles(entity.getDetallePedidos()))
                .empleadosIds(mapearEmpleadosIds(entity.getEmpleados()))
                .estadoCocina(entity.getEstadoCocina() == null ? EEstadoCocina.PENDIENTE : entity.getEstadoCocina())
                .ubicacion(ubicacionDe(entity))
                .total(totalDe(entity))
                .clienteNombre(entity.getCliente() == null ? null : entity.getCliente().getNombre())
                .linkPago(null)
                .cuentaCerrada(entity instanceof PedidoLugarEntity l && l.isCuentaCerrada())
                .fechaCierreCuenta(entity instanceof PedidoLugarEntity lugar ? lugar.getFechaCierreCuenta() : null)
                .pagaAlEntregar(entity instanceof PedidoLugarEntity pl && pl.isPagaAlEntregar())
                .build();
    }

    private List<DetallePedidoResponse> mapearDetalles(List<DetallePedidoEntity> detalles) {
        if (detalles == null || detalles.isEmpty()) return new ArrayList<>();
        return detalles.stream()
                .map(d -> DetallePedidoResponse.builder()
                        .publicId(d.getPublicId())
                        .cantidad(d.getCantidad())
                        .precio(d.precioUnitario())
                        .producto(mapearProducto(d.getProducto()))
                        .estadoCocina(d.estadoCocinaActual())
                        .fechaCreacion(d.getFechaCreacion() != null || d.getPedido() == null
                                ? d.getFechaCreacion() : d.getPedido().getFechaCreacion())
                        .build())
                .toList();
    }

    private ProductoDTO mapearProducto(ProductoEntity p) {
        if (p == null) return null;
        ProductoDTO dto = new ProductoDTO();
        dto.setPublicId(p.getPublicId());
        dto.setNombre(p.getNombre());
        dto.setPrecio(p.getPrecio());
        dto.setCategoria(p.getCategoria());
        dto.setProductoDisponible(p.getProductoDisponible());
        return dto;
    }

    private List<UUID> mapearEmpleadosIds(List<EmpleadoEntity> empleados) {
        if (empleados == null || empleados.isEmpty()) return new ArrayList<>();
        return empleados.stream()
                .map(EmpleadoEntity::getPublicId)
                .toList();
    }

    /**
     * Solo un pedido online sin pagar vence: carpa o sombrilla con cliente, PENDIENTE_PAGO y que no paga al entregar
     * (el pedido para llevar del cajero que paga ahora nace cobrado). Mismo plazo que la preferencia y el scheduler.
     */
    private LocalDateTime vencimientoPagoDe(PedidoEntity entity) {
        if (!(entity instanceof PedidoLugarEntity lugar)) return null;
        if (lugar.getTipoPedido() == ETipoPedido.MESA || lugar.isPagaAlEntregar() || lugar.getCliente() == null) return null;
        if (lugar.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO || lugar.getFechaCreacion() == null) return null;
        return lugar.getFechaCreacion().plusMinutes(PedidoLugarEntity.MINUTOS_PARA_PAGAR_ONLINE);
    }

    private String ubicacionDe(PedidoEntity entity) {
        if (!(entity instanceof PedidoLugarEntity lugar) || lugar.getPedido() == null) return null;
        // La relación es lazy: hay que "desenvolver" el proxy para poder preguntar el tipo real
        RecursoEntity recurso = (RecursoEntity) Hibernate.unproxy(lugar.getPedido());
        if (recurso instanceof CarpaEntity c) return "Carpa " + c.getNumero() + " — Pasillo " + c.getPasillo();
        if (recurso instanceof SombrillaEntity s) return "Sombrilla " + s.getNumero();
        if (recurso instanceof MesaEntity m) return "Mesa " + m.getNumero();
        return recurso.getNombre();
    }

    private double totalDe(PedidoEntity entity) {
        if (entity.getDetallePedidos() == null) return 0;
        return entity.getDetallePedidos().stream().mapToDouble(DetallePedidoEntity::getPrecio).sum();
    }
}