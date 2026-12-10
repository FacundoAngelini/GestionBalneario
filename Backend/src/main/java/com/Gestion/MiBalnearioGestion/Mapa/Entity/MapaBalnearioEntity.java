package com.Gestion.MiBalnearioGestion.Mapa.Entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * El mapa del balneario: una sola imagen, guardada en Cloudinary.
 *
 * El id es fijo ({@link #ID_UNICO}): la clave primaria asegura que nunca haya dos mapas,
 * aunque dos personas suban uno al mismo tiempo.
 */
@Entity
@Table(name = "mapa_balneario")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MapaBalnearioEntity {

    public static final Long ID_UNICO = 1L;

    @Id
    private Long id;

    // La URL es la que se muestra; el id hace falta para borrarla de Cloudinary
    @Column(name = "url", nullable = false, length = 500)
    private String url;

    @Column(name = "id_cloudinary", nullable = false)
    private String idCloudinary;

    // Texto alternativo opcional
    @Column(name = "descripcion", length = 150)
    private String descripcion;

    @Column(name = "fecha_subida", nullable = false)
    private LocalDateTime fechaSubida;
}
