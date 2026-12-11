package com.Gestion.MiBalnearioGestion.Pedidos.Entity;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import jakarta.persistence.*;
import lombok.*;
import jakarta.persistence.PrePersist;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.EEstadoCocina;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "pedidos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Inheritance(strategy = InheritanceType.JOINED)
public class PedidoEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="public_id", unique=true, nullable=false, updatable = false)
    @UuidGenerator
    private UUID publicId;

    @Column(name="fecha_pedido", nullable = false)
    private LocalDate fechaPedido;

    @Enumerated(EnumType.STRING)
    @Column(name="tipo_pedido", nullable = false)
    private ETipoPedido tipoPedido;

    @Enumerated(EnumType.STRING)
    @Column(name="estado_pedido", nullable = false)
    private EEstadoPedido estadoPedido;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado_cocina")
    private EEstadoCocina estadoCocina;

    @PrePersist
    void iniciarEstadoCocina() {
        if (estadoCocina == null) estadoCocina = EEstadoCocina.PENDIENTE;
    }

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.ALL)
    private List<DetallePedidoEntity> detallePedidos = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name="pedido_empleados",
            joinColumns = @JoinColumn(name="pedido_id"),
            inverseJoinColumns = @JoinColumn(name="empleado_id")
    )
    private List<EmpleadoEntity> empleados = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = true)
    private ClienteEntity cliente;

    /** Guarda en cada línea vieja (sin estado propio) el estado del pedido. Llamarlo antes de cambiar el del pedido. */
    public void fijarEstadoDeLineasViejas() {
        if (detallePedidos == null) return;
        detallePedidos.stream()
                .filter(d -> d.getEstadoCocina() == null)
                .forEach(d -> d.setEstadoCocina(d.estadoCocinaActual()));
    }

    /** El pedido está tan avanzado como su producto más atrasado; sin productos, PENDIENTE. */
    public void recalcularEstadoCocina() {
        estadoCocina = detallePedidos == null ? EEstadoCocina.PENDIENTE : detallePedidos.stream()
                .map(DetallePedidoEntity::estadoCocinaActual)
                .min(Comparator.naturalOrder())
                .orElse(EEstadoCocina.PENDIENTE);
    }

    public boolean tieneProductosEn(EEstadoCocina estado) {
        return detallePedidos != null && detallePedidos.stream().anyMatch(d -> d.estadoCocinaActual() == estado);
    }

}
