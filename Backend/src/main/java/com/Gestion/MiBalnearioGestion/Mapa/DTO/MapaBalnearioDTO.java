package com.Gestion.MiBalnearioGestion.Mapa.DTO;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

/** El mapa tal como sale por la API. El id de Cloudinary no se expone. */
@Schema(description = "Mapa del balneario")
public record MapaBalnearioDTO(
        @Schema(description = "URL https de la imagen", example = "https://res.cloudinary.com/demo/image/upload/v1/arenadesk/mapa/abc.jpg")
        String url,
        @Schema(description = "Texto alternativo del mapa, o null si no tiene", example = "Plano con los pasillos de carpas")
        String descripcion,
        @Schema(description = "Fecha y hora en que se subió")
        LocalDateTime fechaSubida
) {}
