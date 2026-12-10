package com.Gestion.MiBalnearioGestion.Clientes.Entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Foto del frente o del dorso del DNI de una solicitud de cambio (G.3, ADR 0016).
 *
 * Es un dato sensible: se guarda en la base (tabla propia, nunca en un DTO ni en una URL pública),
 * solo la ven ADMIN, GERENTE y ADMINISTRACION por un endpoint con @PreAuthorize, y se borra en la misma
 * transacción que resuelve la solicitud. Tabla aparte para que listar solicitudes no lea los bytes.
 */
@Entity
@Table(name = "solicitud_fotos_dni", uniqueConstraints = {
        @UniqueConstraint(name = "uk_foto_dni_solicitud_lado", columnNames = {"solicitud_id", "lado"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FotoDniSolicitudEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "solicitud_id", nullable = false)
    private SolicitudClienteEntity solicitud;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private ELadoDni lado;

    /** Tipo real según la firma de bytes: image/jpeg, image/png o image/webp. */
    @Column(name = "tipo_contenido", nullable = false, length = 20)
    private String tipoContenido;

    @Column(nullable = false)
    private int tamanio;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] contenido;

    @Column(name = "fecha_subida", nullable = false)
    private LocalDateTime fechaSubida;
}
