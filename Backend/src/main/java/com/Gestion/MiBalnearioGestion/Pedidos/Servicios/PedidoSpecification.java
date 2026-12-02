package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import org.springframework.data.jpa.domain.PredicateSpecification;

import java.time.LocalDate;
import java.util.Set;

public class PedidoSpecification {

    public static PredicateSpecification<PedidoEntity> tipoIgual(ETipoPedido tipoPedido) {
        return (root, cb) -> tipoPedido == null
                ? cb.conjunction()
                : cb.equal(root.get("tipoPedido"), tipoPedido);
    }

    // null = sin restricción; conjunto vacío = ningún pedido
    public static PredicateSpecification<PedidoEntity> tipoEn(Set<ETipoPedido> tipos) {
        return (root, cb) -> {
            if (tipos == null) return cb.conjunction();
            if (tipos.isEmpty()) return cb.disjunction();
            return root.get("tipoPedido").in(tipos);
        };
    }

    public static PredicateSpecification<PedidoEntity> estadoIgual(EEstadoPedido estadoPedido) {
        return (root, cb) -> estadoPedido == null
                ? cb.conjunction()
                : cb.equal(root.get("estadoPedido"), estadoPedido);
    }
    public static PredicateSpecification<PedidoEntity> fechaIgual(LocalDate fecha) {
        return (root, cb) -> fecha == null
                ? cb.conjunction()
                : cb.equal(root.get("fechaPedido"), fecha);
    }
}