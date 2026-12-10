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

    /**
     * Plazo para pagar un pedido online (decisión firme: 10 minutos). Lo usan la preferencia de Mercado Pago,
     * el scheduler que cancela los vencidos y el vencimiento que ve el cliente (PedidoResponse.vencimientoPago).
     * El texto del mail (EmailService) dice lo mismo.
     */
    public static final int MINUTOS_PARA_PAGAR_ONLINE = 10;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurso_id", nullable = false)
    private RecursoEntity pedido;

    // Solo para mesas: con valor, la cuenta está cerrada y no acepta más ítems
    @Column(name = "fecha_cierre_cuenta")
    private LocalDateTime fechaCierreCuenta;

    public boolean isCuentaCerrada() {
        return fechaCierreCuenta != null;
    }

    // Solo pedidos para llevar del cajero: entra a cocina sin pagar y lo cobra el repartidor al entregar.
    // Puede ser null en pedidos anteriores a la columna: se toma como false.
    @Column(name = "paga_al_entregar")
    private Boolean pagaAlEntregar;

    public boolean isPagaAlEntregar() {
        return Boolean.TRUE.equals(pagaAlEntregar);
    }
}