package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Specification;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EFiltroEstadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EestadoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoPedidoLugarEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

public class PagoSpecification {

    public static PredicateSpecification<PagoEntity> estadoIgual(EestadoPago estado) {
        return (root, cb) -> estado == null
                ? cb.conjunction()
                : cb.equal(root.get("eestadoPago"), estado);
    }

    public static PredicateSpecification<PagoEntity> metodoPagoIgual(MetodoPago metodo) {
        return (root, cb) -> metodo == null
                ? cb.conjunction()
                : cb.equal(root.get("metodoPago"), metodo);
    }

    public static PredicateSpecification<PagoEntity> montoIgual(Double monto) {
        return (root, cb) -> monto == null
                ? cb.conjunction()
                : cb.equal(root.get("monto"), monto);
    }

    public static PredicateSpecification<PagoEntity> montoMayorOIgual(Double montoMinimo) {
        return (root, cb) -> montoMinimo == null
                ? cb.conjunction()
                : cb.greaterThanOrEqualTo(root.get("monto"), montoMinimo);
    }

    public static PredicateSpecification<PagoEntity> montoMenorOIgual(Double montoMaximo) {
        return (root, cb) -> montoMaximo == null
                ? cb.conjunction()
                : cb.lessThanOrEqualTo(root.get("monto"), montoMaximo);
    }

    public static PredicateSpecification<PagoEntity> fechaPagoIgual(LocalDate fecha) {
        return (root, cb) -> fecha == null
                ? cb.conjunction()
                : cb.equal(root.get("fechaPago"), fecha);
    }

    public static PredicateSpecification<PagoEntity> fechaPagoDesde(LocalDate fechaDesde) {
        return (root, cb) -> fechaDesde == null
                ? cb.conjunction()
                : cb.greaterThanOrEqualTo(root.get("fechaPago"), fechaDesde);
    }

    public static PredicateSpecification<PagoEntity> fechaPagoHasta(LocalDate fechaHasta) {
        return (root, cb) -> fechaHasta == null
                ? cb.conjunction()
                : cb.lessThanOrEqualTo(root.get("fechaPago"), fechaHasta);
    }

    /** RESERVA o PEDIDO según la subclase del pago (herencia JOINED). Null: sin filtro. */
    public static Specification<PagoEntity> tipoIgual(ETipoPago tipo) {
        return (root, query, cb) -> {
            if (tipo == null) {
                return cb.conjunction();
            }
            Class<? extends PagoEntity> clase = tipo == ETipoPago.RESERVA
                    ? PagoReservaEntity.class
                    : PagoPedidoLugarEntity.class;
            return cb.equal(root.type(), clase);
        };
    }

    /** Filtro de estado del listado (C.7): estado del pago o estado de sus pagos a devolver. */
    public static Specification<PagoEntity> estadoFiltro(EFiltroEstadoPago filtro) {
        return (root, query, cb) -> {
            if (filtro == null) {
                return cb.conjunction();
            }
            return switch (filtro) {
                case APROBADO -> cb.equal(root.get("eestadoPago"), EestadoPago.PAGADO);
                case PENDIENTE -> root.get("eestadoPago").in(EestadoPago.PENDIENTE, EestadoPago.EN_PROCESO);
                case ANULADO -> cb.equal(root.get("eestadoPago"), EestadoPago.ANULADO);
                case RECHAZADO -> cb.equal(root.get("eestadoPago"), EestadoPago.RECHAZADO);
                case A_DEVOLVER -> cb.exists(devoluciones(root, query, cb, EEstadoDevolucion.PENDIENTE));
                case DEVUELTO -> cb.and(
                        cb.exists(devoluciones(root, query, cb, EEstadoDevolucion.DEVUELTO)),
                        cb.not(cb.exists(devoluciones(root, query, cb, EEstadoDevolucion.PENDIENTE))));
            };
        };
    }

    /** Pagos a devolver de este pago con el estado indicado. */
    private static Subquery<Long> devoluciones(Root<PagoEntity> root, CriteriaQuery<?> query,
                                               CriteriaBuilder cb, EEstadoDevolucion estado) {
        Subquery<Long> sub = query.subquery(Long.class);
        Root<PagoADevolverEntity> d = sub.from(PagoADevolverEntity.class);
        Predicate mismoPago = cb.equal(d.get("pago"), root);
        sub.select(d.get("id")).where(mismoPago, cb.equal(d.get("estado"), estado));
        return sub;
    }
}
