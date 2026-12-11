package com.Gestion.MiBalnearioGestion.Clientes.Entity;

import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ReservaEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Solicitud de un cliente que revisa el personal (ADMIN, GERENTE o ADMINISTRACION).
 * Tipos: reactivación de la cuenta (G.2), cambio de DNI (G.3) y cancelación de una reserva pagada (ADR 0017).
 * Los datos propios de un tipo van en columnas que admiten null (el DNI pedido y el anterior, la reserva). Las fotos del DNI están en
 * {@link FotoDniSolicitudEntity} y se borran al resolver.
 * Una sola pendiente por cliente y tipo (en la cancelación, por reserva): lo garantiza el servicio bloqueando
 * la fila del cliente o la de la reserva.
 */
@Entity
@Table(name = "solicitudes_cliente", indexes = {
        @Index(name = "idx_solicitud_cliente_estado", columnList = "cliente_id, tipo, estado"),
        @Index(name = "idx_solicitud_estado_fecha", columnList = "estado, fecha_solicitud")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudClienteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", unique = true, nullable = false, updatable = false)
    @UuidGenerator
    private UUID publicId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private ETipoSolicitud tipo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private EEstadoSolicitud estado;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private ClienteEntity cliente;

    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDateTime fechaSolicitud;

    /** Lo que escribió el cliente al pedirla (opcional). */
    @Column(length = 300)
    private String comentario;

    @Column(name = "fecha_resolucion")
    private LocalDateTime fechaResolucion;

    /** Usuario de quien la resolvió. */
    @Column(name = "revisor_usuario", length = 100)
    private String revisorUsuario;

    /** Ficha de empleado de quien la resolvió (null para el administrador supremo). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "revisor_id")
    private EmpleadoEntity revisor;

    /** Motivo del rechazo: el cliente lo recibe por mail. */
    @Column(name = "motivo_rechazo", length = 300)
    private String motivoRechazo;

    /** Cambio de DNI: el número que pide el cliente. */
    @Column(name = "dni_solicitado")
    private Integer dniSolicitado;

    /** Cambio de DNI aprobado: el número que tenía el cliente antes del cambio. */
    @Column(name = "dni_anterior")
    private Integer dniAnterior;

    /** Cancelación: la reserva pagada que el cliente quiere cancelar. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserva_id")
    private ReservaEntity reserva;

    public boolean estaPendiente() {
        return estado == EEstadoSolicitud.PENDIENTE;
    }

    public void resolver(EEstadoSolicitud nuevoEstado, String usuario, EmpleadoEntity empleado, String motivo) {
        this.estado = nuevoEstado;
        this.fechaResolucion = LocalDateTime.now();
        this.revisorUsuario = usuario;
        this.revisor = empleado;
        this.motivoRechazo = motivo;
    }
}
