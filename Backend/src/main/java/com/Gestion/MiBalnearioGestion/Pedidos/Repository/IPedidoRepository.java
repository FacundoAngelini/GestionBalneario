package com.Gestion.MiBalnearioGestion.Pedidos.Repository;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoLugarEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IPedidoRepository extends JpaRepository<PedidoEntity, Long>, JpaSpecificationExecutor<PedidoEntity> {
    Optional<PedidoEntity> findByPublicId(UUID publicId);

    // Pedidos de un cliente, del más nuevo al más viejo (GET /pedidos/mios)
    List<PedidoEntity> findByCliente_PublicIdOrderByFechaCreacionDesc(UUID clientePublicId);

    // Cuentas de mesa en un estado dado, con su mesa cargada (GET /pedidos/mesas)
    @EntityGraph(attributePaths = "pedido")
    List<PedidoLugarEntity> findByTipoPedidoAndEstadoPedidoOrderByFechaCreacionDesc(
            ETipoPedido tipoPedido, EEstadoPedido estadoPedido);

    // Pedidos de un tipo en alguno de esos estados de cocina, con sus productos (GET /pedidos/mesas/pedidos-listos)
    @EntityGraph(attributePaths = {"detallePedidos", "detallePedidos.producto"})
    List<PedidoEntity> findByTipoPedidoAndEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
            ETipoPedido tipoPedido, List<EEstadoCocina> estadosCocina, EEstadoPedido estadoExcluido);

    // Pedidos de un día, con sus productos, del más nuevo al más viejo (GET /pedidos/entregados)
    @EntityGraph(attributePaths = {"detallePedidos", "detallePedidos.producto"})
    List<PedidoEntity> findByFechaPedidoAndEstadoPedidoNotOrderByFechaCreacionDesc(
            LocalDate fechaPedido, EEstadoPedido estadoExcluido);

    // Lee y bloquea la fila del pedido hasta el fin de la transacción
    // Usarlo como primera lectura del pedido en la transacción: si ya estaba cargado, se devuelve la copia en memoria.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PedidoEntity p WHERE p.publicId = :publicId")
    Optional<PedidoEntity> bloquearPorPublicId(@Param("publicId") UUID publicId);
    List<PedidoEntity> findByEstadoPedidoAndFechaCreacionBefore(EEstadoPedido estado, LocalDateTime limite);
    List<PedidoEntity> findByEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
            List<EEstadoCocina> estados, EEstadoPedido excluido);

    List<PedidoEntity> findByEstadoCocinaAndEstadoPedidoNotOrderByFechaCreacionAsc(
            EEstadoCocina estado, EEstadoPedido excluido);

    // Pedidos de una mesa (por número) en un estado dado, del más nuevo al más viejo
    @Query("SELECT p FROM PedidoLugarEntity p " +
            "WHERE TREAT(p.pedido AS MesaEntity).numero = :numero " +
            "AND p.tipoPedido = :tipo AND p.estadoPedido = :estado " +
            "ORDER BY p.fechaCreacion DESC")
    List<PedidoLugarEntity> findPedidosDeMesa(@Param("numero") int numero,
                                              @Param("tipo") ETipoPedido tipo,
                                              @Param("estado") EEstadoPedido estado);

    // Todas las cuentas de una mesa, en cualquier estado; fecha opcional
    @Query("SELECT p FROM PedidoLugarEntity p " +
            "WHERE TREAT(p.pedido AS MesaEntity).numero = :numero " +
            "AND p.tipoPedido = :tipo " +
            "AND (:fecha IS NULL OR p.fechaPedido = :fecha) " +
            "ORDER BY p.fechaCreacion DESC")
    List<PedidoLugarEntity> findHistorialDeMesa(@Param("numero") int numero,
                                                @Param("tipo") ETipoPedido tipo,
                                                @Param("fecha") LocalDate fecha);
}
