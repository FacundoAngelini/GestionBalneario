package com.Gestion.MiBalnearioGestion.Pagos.Repository;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IPagoADevolverRepository extends JpaRepository<PagoADevolverEntity, Long> {
    boolean existsByPaymentIdMp(String paymentIdMp);

    /** Lo pendiente de devolver, del más viejo al más nuevo. */
    List<PagoADevolverEntity> findByEstadoOrderByFechaRegistroAsc(EEstadoDevolucion estado);

    /** Lo ya devuelto, la devolución más reciente primero. */
    List<PagoADevolverEntity> findByEstadoOrderByFechaRegistroDevolucionDesc(EEstadoDevolucion estado);

    /** Pagos a devolver de las reservas del cliente (C.6c), el más nuevo primero. */
    @Query("SELECT d FROM PagoADevolverEntity d, PagoReservaEntity p "
            + "WHERE d.pago = p AND p.reserva.cliente = :cliente ORDER BY d.fechaRegistro DESC")
    List<PagoADevolverEntity> deReservasDelCliente(@Param("cliente") ClienteEntity cliente);

    /** Pagos a devolver de los pedidos del cliente (C.6c), el más nuevo primero. */
    @Query("SELECT d FROM PagoADevolverEntity d, PagoPedidoLugarEntity p "
            + "WHERE d.pago = p AND p.pedido.cliente = :cliente ORDER BY d.fechaRegistro DESC")
    List<PagoADevolverEntity> dePedidosDelCliente(@Param("cliente") ClienteEntity cliente);

    /** Bloqueado para que dos personas no registren la misma devolución a la vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PagoADevolverEntity p WHERE p.publicId = :publicId")
    Optional<PagoADevolverEntity> bloquearPorPublicId(@Param("publicId") UUID publicId);

    /**
     * Cuántos pagos a devolver tiene cada pago, por estado (C.7). Cada fila: id del pago, estado, cantidad.
     * Una sola consulta por página del listado.
     */
    @Query("SELECT d.pago.id, d.estado, COUNT(d) FROM PagoADevolverEntity d "
            + "WHERE d.pago.id IN :pagoIds GROUP BY d.pago.id, d.estado")
    List<Object[]> contarPorPagoYEstado(@Param("pagoIds") Collection<Long> pagoIds);

    /** Pagos a devolver de un pago (detalle de C.7), el más nuevo primero. */
    List<PagoADevolverEntity> findByPago_IdOrderByFechaRegistroDesc(Long pagoId);
}
