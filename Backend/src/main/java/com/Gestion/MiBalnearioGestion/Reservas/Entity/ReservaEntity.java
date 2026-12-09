package com.Gestion.MiBalnearioGestion.Reservas.Entity;

import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoReservaEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Entity.RecursoEntity;
import com.Gestion.MiBalnearioGestion.Recursos.Enum.EModalidad;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name="reservas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservaEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="public_id", unique=true, nullable=false, updatable = false)
    @UuidGenerator
    private UUID publicId;

    @Column(name="fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name="fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(name="reservado", nullable = false)
    private boolean reservado;

    @Enumerated(EnumType.STRING)
    @Column(name="estado_reserva", nullable = false)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private EReservaEstado estadoReserva;

    @Column(name="monto_total", nullable = false)
    private double montoTotal;

    @Column(name = "disponible_desde")
    private LocalDate disponibleDesde;

    @Column(name = "disponible_hasta")
    private LocalDate disponibleHasta;

    /** Hay un aviso (REQUIERE_REVISION) que el personal todavía no resolvió. */
    @Column(name = "requiere_revision", nullable = false, columnDefinition = "bit not null default 0")
    private boolean requiereRevision;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Enumerated(EnumType.STRING)
    @Column(name = "modalidad", nullable = false, columnDefinition = "varchar(20) default 'DIA'")
    private EModalidad modalidad;

    @ManyToOne
    @JoinColumn(name="cliente_id", nullable = false)
    private ClienteEntity cliente;

    @ManyToMany
    @JoinTable(
            name="reserva_recurso",
            joinColumns = @JoinColumn (name="reserva_id"),
            inverseJoinColumns = @JoinColumn(name="recurso_id")
    )
    @JsonManagedReference
    private List<RecursoEntity> recursos = new ArrayList<>();

    @OneToOne(mappedBy = "reserva")
    @JsonManagedReference
    private PagoReservaEntity pagosReservaaa;
}
