package com.Gestion.MiBalnearioGestion.Pedidos.Entity;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name="detalle_pedido")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DetallePedidoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="public_id", unique=true, nullable=false, updatable = false)
    @UuidGenerator
    private UUID publicId;

    @Column(name="cantidad", nullable = false)
    private int cantidad;

    @Column(name="precio", nullable = false)
    private double precio;

    /** Avance de este producto en cocina. Null en líneas viejas: vale el estado del pedido (estadoCocinaActual). */
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_cocina")
    private EEstadoCocina estadoCocina;

    /** Cuándo se cargó este producto. Null en líneas viejas: vale la fecha del pedido. */
    @Column(name = "fecha_creacion", updatable = false)
    private LocalDateTime fechaCreacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "producto_id", referencedColumnName = "id", nullable = false)
    private ProductoEntity producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id", referencedColumnName = "id", nullable = false)
    private PedidoEntity pedido;

    /** `precio` guarda el importe de la línea (unitario × cantidad); esto devuelve el de una unidad. */
    public double precioUnitario() {
        return cantidad == 0 ? 0 : precio / cantidad;
    }

    /** Estado de este producto; si no tiene uno propio (línea vieja), el del pedido. */
    public EEstadoCocina estadoCocinaActual() {
        if (estadoCocina != null) return estadoCocina;
        return pedido == null || pedido.getEstadoCocina() == null ? EEstadoCocina.PENDIENTE : pedido.getEstadoCocina();
    }
}
