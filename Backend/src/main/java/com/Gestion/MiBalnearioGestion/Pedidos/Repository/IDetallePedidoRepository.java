package com.Gestion.MiBalnearioGestion.Pedidos.Repository;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.DetallePedidoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface IDetallePedidoRepository extends JpaRepository<DetallePedidoEntity, Long> {
    Optional<DetallePedidoEntity> findByPublicId(UUID id);

    /** Id público del pedido de una línea, sin cargar ninguno de los dos: permite bloquear el pedido antes de leerlo. */
    @Query("SELECT d.pedido.publicId FROM DetallePedidoEntity d WHERE d.publicId = :detallePublicId")
    Optional<UUID> buscarPedidoDeLaLinea(@Param("detallePublicId") UUID detallePublicId);
}
