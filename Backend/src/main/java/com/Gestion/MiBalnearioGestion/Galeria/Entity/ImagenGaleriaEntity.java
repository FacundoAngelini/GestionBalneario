package com.Gestion.MiBalnearioGestion.Galeria.Entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Una imagen de la galería pública del balneario, guardada en Cloudinary.
 * Como máximo una es la portada; si hay imágenes, siempre hay una portada.
 */
@Entity
@Table(name = "galeria_imagenes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImagenGaleriaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", unique = true, nullable = false, updatable = false)
    @UuidGenerator
    private UUID publicId;

    // La URL es la que se muestra; el id hace falta para borrarla de Cloudinary
    @Column(name = "url", nullable = false, length = 500)
    private String url;

    @Column(name = "id_cloudinary", nullable = false)
    private String idCloudinary;

    // Texto alternativo opcional
    @Column(name = "descripcion", length = 150)
    private String descripcion;

    @Column(name = "portada", nullable = false)
    private Boolean portada;

    @Column(name = "fecha_subida", nullable = false, updatable = false)
    private LocalDateTime fechaSubida;
}
