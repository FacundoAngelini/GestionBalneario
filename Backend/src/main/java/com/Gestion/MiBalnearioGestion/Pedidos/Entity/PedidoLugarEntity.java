package com.Gestion.MiBalnearioGestion.Pedidos.Entity;

import com.Gestion.MiBalnearioGestion.Recursos.Entity.CarpaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
@Entity
@Table(name = "pedido_lugar")
@Getter @Setter @NoArgsConstructor @SuperBuilder
public class PedidoLugarEntity extends PedidoEntity {
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurso_id", nullable = false)
    private RecursoEntity pedido;

    // Solo para mesas: con valor, la cuenta está cerrada y no acepta más ítems
    @Column(name = "fecha_cierre_cuenta")
    private LocalDateTime fechaCierreCuenta;

    public boolean isCuentaCerrada() {
        return fechaCierreCuenta != null;
    }
}