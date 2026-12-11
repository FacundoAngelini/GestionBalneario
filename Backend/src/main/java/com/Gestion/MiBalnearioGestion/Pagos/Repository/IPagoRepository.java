package com.Gestion.MiBalnearioGestion.Pagos.Repository;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroDelDia;
import com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CobroPedidoDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IPagoRepository extends JpaRepository<PagoEntity, Long>, JpaSpecificationExecutor<PagoEntity> {
    Optional<PagoEntity>findByPublicId(UUID publicId);
    boolean existsByPaymentIdMp(String paymentIdMp);
    @Query("SELECT p FROM PagoReservaEntity p WHERE p.reserva.publicId = :reservaPublicId")
    Optional<PagoEntity> findByReservaPublicId(@Param("reservaPublicId") UUID reservaPublicId);
    @Query("SELECT p FROM PagoEntity p WHERE TYPE(p) = PagoPedidoLugarEntity " +
            "AND TREAT(p AS PagoPedidoLugarEntity).pedido.publicId = :publicId")
    Optional<PagoEntity> findPagoPorPedidoLugar(@Param("publicId") UUID publicId);

    /** Cómo se cobró cada pedido pagado de la lista (GET /pedidos). */
    @Query("SELECT new com.Gestion.MiBalnearioGestion.Pedidos.DTOs.CobroPedidoDTO("
            + "p.pedido.publicId, p.monto, p.descuento, p.metodoPago, "
            + "CASE WHEN p.paymentIdMp IS NULL THEN false ELSE true END) "
            + "FROM PagoPedidoLugarEntity p WHERE p.pedido.publicId IN :pedidos "
            + "AND p.eestadoPago = com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago.PAGADO")
    List<CobroPedidoDTO> cobrosDePedidos(@Param("pedidos") Collection<UUID> pedidos);

    /**
     * Cobros de pedidos hechos entre esas fechas (cierre del día), pagados o anulados después. Va por la fecha
     * del ticket, que es la del cobro: la del pago online es la de creación del pedido.
     */
    @Query("SELECT new com.Gestion.MiBalnearioGestion.Pagos.DTOs.CobroDelDia("
            + "p.monto, p.metodoPago, p.eestadoPago, p.paymentIdMp, e.publicId, e.nombre, e.apellido, r.tipoRol) "
            + "FROM PagoPedidoLugarEntity p JOIN p.ticket t LEFT JOIN t.empleado e LEFT JOIN e.rol r "
            + "WHERE t.fechaTicket >= :desde AND t.fechaTicket < :hasta "
            + "AND p.eestadoPago IN (com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago.PAGADO, "
            + "com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago.ANULADO)")
    List<CobroDelDia> cobrosDePedidosEntre(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);
}
