package com.Gestion.MiBalnearioGestion.Pedidos.Repository;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IPedidoRepository extends JpaRepository<PedidoEntity, Long>, JpaSpecificationExecutor<PedidoEntity> {
    Optional<PedidoEntity> findByPublicId(UUID publicId);
    List<PedidoEntity> findByEstadoPedidoAndFechaCreacionBefore(EEstadoPedido estado, LocalDateTime limite);
    List<PedidoEntity> findByEstadoCocinaInAndEstadoPedidoNotOrderByFechaCreacionAsc(
            List<EEstadoCocina> estados, EEstadoPedido excluido);

    List<PedidoEntity> findByEstadoCocinaAndEstadoPedidoNotOrderByFechaCreacionAsc(
            EEstadoCocina estado, EEstadoPedido excluido);

}
