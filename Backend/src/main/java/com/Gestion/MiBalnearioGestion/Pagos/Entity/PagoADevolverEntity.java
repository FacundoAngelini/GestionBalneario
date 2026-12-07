package com.Gestion.MiBalnearioGestion.Pagos.Entity;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Pago aprobado de Mercado Pago que entró pero no se aplicó (segundo pago, monto o referencia que no coinciden).
 * Queda para devolverlo a mano desde Mercado Pago; no cambia el estado de la reserva ni del pedido.
 * El id de Mercado Pago es único: un aviso repetido del mismo pago no se registra dos veces.
 */
@Entity
@Table(name = "pagos_a_devolver")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagoADevolverEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_id_mp", nullable = false, unique = true)
    private String paymentIdMp;

    /** Pago local al que apuntaba la referencia externa; null si la referencia no se reconoce. */
    @ManyToOne
    @JoinColumn(name = "pago_id")
    private PagoEntity pago;

    /** Lo que informó Mercado Pago (puede venir null). */
    @Column(name = "monto", precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "moneda", length = 10)
    private String moneda;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo", nullable = false, length = 30)
    private EMotivoDevolucion motivo;

    @Column(name = "detalle", length = 500)
    private String detalle;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;
}
