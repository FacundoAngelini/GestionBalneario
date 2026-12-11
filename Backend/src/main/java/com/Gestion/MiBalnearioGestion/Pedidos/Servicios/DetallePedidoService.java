package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ConflictoEstadoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.DetallePedidoRequest;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IDetallePedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Repository.IPedidoRepository;
import com.Gestion.MiBalnearioGestion.Pedidos.Servicios.Interfaces.IDetallePedidoService;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import com.Gestion.MiBalnearioGestion.Productos.Repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DetallePedidoService implements IDetallePedidoService {

    private final IDetallePedidoRepository detallePedidoRepository;
    private final IPedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final AlcancePedidos alcancePedidos;

    @Transactional
    @Override
    public DetallePedidoEntity crearDetallePedido(DetallePedidoRequest request, PedidoEntity pedido) {
        ProductoEntity producto = productoRepository.findByPublicId(request.getProductoId())
                .orElseThrow(() -> new EntidadNoEncontradaException("Producto no encontrado: " + request.getProductoId(), "ProductoEntity"));

        if (!producto.getProductoDisponible()) {
            throw new DatosInvalidoException("Lo sentimos. El producto '" + producto.getNombre() + "' no está disponible actualmente", "DetallesPedidoEntity");
        }

        double precioCalculado = producto.getPrecio() * request.getCantidad();

        DetallePedidoEntity detalle = DetallePedidoEntity.builder()
                .publicId(UUID.randomUUID())
                .cantidad(request.getCantidad())
                .precio(precioCalculado)
                .producto(producto)
                .pedido(pedido)
                .estadoCocina(EEstadoCocina.PENDIENTE)
                .fechaCreacion(LocalDateTime.now())
                .build();

        return detallePedidoRepository.save(detalle);
    }

    /**
     * Primero se bloquea el pedido y recién después se lee, igual que al cobrar: no se quita un producto de una
     * cuenta que se está cobrando. READ_COMMITTED para que las líneas se lean como quedaron después del bloqueo
     * y no como estaban al buscar el id del pedido.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public void eliminarDetalle(UUID detallePublicId) {
        UUID pedidoPublicId = detallePedidoRepository.buscarPedidoDeLaLinea(detallePublicId)
                .orElseThrow(() -> lineaNoEncontrada(detallePublicId));
        PedidoEntity pedido = pedidoRepository.bloquearPorPublicId(pedidoPublicId)
                .orElseThrow(() -> new EntidadNoEncontradaException(
                        "Pedido no encontrado", pedidoPublicId.toString()));
        alcancePedidos.verificar(pedido);

        // Solo se quitan productos de una mesa sin cobrar y con la cuenta abierta
        // Carpa y sombrilla tienen el monto fijado al cargarse (link de Mercado Pago o cobro): se cancelan y se cargan de nuevo.
        if (pedido.getTipoPedido() != ETipoPedido.MESA) {
            throw new DatosInvalidoException(
                    "Solo se quitan productos de un pedido de mesa. Para carpa o sombrilla, cancelá el pedido y cargalo de nuevo", "DetallesPedidoEntity");
        }
        if (pedido instanceof PedidoLugarEntity lugar && lugar.isCuentaCerrada()) {
            throw new ConflictoEstadoException("La cuenta de la mesa está cerrada. No se pueden quitar productos.");
        }
        if (pedido.getEstadoPedido() != EEstadoPedido.PENDIENTE_PAGO) {
            throw new ConflictoEstadoException("La mesa ya fue cobrada o cancelada. No se pueden quitar productos.");
        }

        // Otra persona pudo quitarla mientras se esperaba el bloqueo
        DetallePedidoEntity detalle = pedido.getDetallePedidos().stream()
                .filter(d -> detallePublicId.equals(d.getPublicId()))
                .findFirst()
                .orElseThrow(() -> lineaNoEncontrada(detallePublicId));

        pedido.fijarEstadoDeLineasViejas();
        pedido.getDetallePedidos().remove(detalle);
        detallePedidoRepository.delete(detalle);
        // Si se quita el producto que faltaba preparar, el pedido no queda trabado en cocina
        pedido.recalcularEstadoCocina();
    }

    private static EntidadNoEncontradaException lineaNoEncontrada(UUID detallePublicId) {
        return new EntidadNoEncontradaException("Línea de pedido no encontrada" + detallePublicId, "DetallePedidoEntity");
    }
}