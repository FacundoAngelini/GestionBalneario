package com.Gestion.MiBalnearioGestion.Pagos.Entity;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EEstadoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.EMotivoDevolucion;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.MetodoPago;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Pago que entró pero hay que devolver: un pago de Mercado Pago que no se aplicó (segundo pago, monto o referencia
 * que no coinciden, pago tardío) o el cobro de un pedido cancelado ya pagado (online o en el mostrador).
 * La devolución se hace a mano (panel de Mercado Pago o caja); ADMIN o GERENTE la registra acá y pasa a DEVUELTO.
 * El id de Mercado Pago es único: un aviso repetido del mismo pago no se registra dos veces. Un cobro en el
 * mostrador no tiene id de Mercado Pago (null).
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

    /** Sin NOT NULL en la base para que ddl-auto pueda agregar la columna con filas existentes. */
    @UuidGenerator
    @Column(name = "public_id", unique = true, updatable = false)
    private UUID publicId;

    /** Null en un cobro del mostrador (y en pagos online anteriores a)*/
    @Column(name = "payment_id_mp", unique = true)
    private String paymentIdMp;

    /** Pago local al que apuntaba la referencia externa; null si la referencia no se reconoce. */
    @ManyToOne
    @JoinColumn(name = "pago_id")
    private PagoEntity pago;

    /** Monto a devolver: lo que informó Mercado Pago (puede venir null) o lo cobrado en el mostrador. */
    @Column(name = "monto", precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "moneda", length = 10)
    private String moneda;

    /** Cómo entró la plata: dice si se devuelve desde Mercado Pago o en caja. */
    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", length = 20)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Column(name = "motivo", nullable = false, length = 30)
    private EMotivoDevolucion motivo;

    @Column(name = "detalle", length = 500)
    private String detalle;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;

    /** Las filas que ya existían quedan PENDIENTE por el valor por omisión de la columna. */
    @Enumerated(EnumType.STRING)
    @ColumnDefault("'PENDIENTE'")
    @Column(name = "estado", nullable = false, length = 20)
    @Builder.Default
    private EEstadoDevolucion estado = EEstadoDevolucion.PENDIENTE;

    // ---- Devolución: se completa al pasar a DEVUELTO ----

    /** Día en que se hizo la devolución (en el panel de Mercado Pago o en caja). */
    @Column(name = "fecha_devolucion")
    private LocalDate fechaDevolucion;

    @Column(name = "monto_devuelto", precision = 12, scale = 2)
    private BigDecimal montoDevuelto;

    @Column(name = "motivo_devolucion", length = 500)
    private String motivoDevolucion;

    /** Usuario que registró la devolución, tomado del token. */
    @Column(name = "devuelto_por", length = 100)
    private String devueltoPor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "devuelto_por_empleado_id")
    private EmpleadoEntity devueltoPorEmpleado;

    /** Cuándo se registró la devolución en el sistema. */
    @Column(name = "fecha_registro_devolucion")
    private LocalDateTime fechaRegistroDevolucion;
}
