package com.Gestion.MiBalnearioGestion.Galeria.DTO;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/** Imagen de la galería tal como sale por la API. El id de Cloudinary no se expone. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
@Schema(description = "Imagen de la galería del balneario")
public class ImagenGaleriaDTO {

    @Schema(description = "UUID público de la imagen", example = "c3d4e5f6-a7b8-9c0d-1e2f-3a4b5c6d7e8f")
    private UUID publicId;

    @Schema(description = "URL https de la imagen", example = "https://res.cloudinary.com/demo/image/upload/v1/arenadesk/galeria/abc.jpg")
    private String url;

    @Schema(description = "Texto alternativo de la imagen, o null si no tiene", example = "Vista de las carpas al atardecer")
    private String descripcion;

    @Schema(description = "Si es la imagen de portada (hay una sola)", example = "true")
    private Boolean portada;

    @Schema(description = "Fecha y hora en que se subió")
    private LocalDateTime fechaSubida;
}
