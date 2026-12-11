package com.Gestion.MiBalnearioGestion.Mapa.Controller;

import com.Gestion.MiBalnearioGestion.Mapa.DTO.MapaBalnearioDTO;
import com.Gestion.MiBalnearioGestion.Mapa.Service.IMapaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/mapa")
@RequiredArgsConstructor
@Tag(name = "Mapa Controller", description = "Mapa del balneario: una imagen única")
public class MapaController {

    private final IMapaService mapaService;

    // SecurityConfig abre solo el GET de esta ruta; el resto pide sesión
    @GetMapping
    @PreAuthorize("permitAll()")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Obtener el mapa (Público)", description = "Devuelve el mapa del balneario. Si todavía no se subió ninguno, responde 204 sin contenido. No requiere autenticación.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Mapa obtenido"),
            @ApiResponse(responseCode = "204", description = "No hay mapa cargado", content = @Content)
    })
    public ResponseEntity<MapaBalnearioDTO> obtener() {
        return mapaService.obtener()
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Subir o reemplazar el mapa", description = "Recibe una imagen JPG, PNG o WEBP de hasta 5 MB en la parte 'imagen' y una descripción opcional de hasta 150 caracteres en la parte 'descripcion' (multipart/form-data). Si ya había un mapa, lo reemplaza y borra el anterior de Cloudinary. Requiere rol ADMIN o GERENTE.",
            // springdoc pondría los textos en la URL: van en el formulario, junto con la imagen
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @Content(
                    mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(types = "object", requiredProperties = {"imagen"}),
                    schemaProperties = {
                            @SchemaProperty(name = "imagen", schema = @Schema(types = "string", format = "binary", description = "Imagen JPG, PNG o WEBP de hasta 5 MB")),
                            @SchemaProperty(name = "descripcion", schema = @Schema(types = "string", maxLength = 150, description = "Texto alternativo opcional, hasta 150 caracteres", example = "Plano con los pasillos de carpas"))
                    })))
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Mapa guardado"),
            @ApiResponse(responseCode = "400", description = "Falta la imagen, no es JPG, PNG o WEBP, o la descripción es muy larga", content = @Content),
            @ApiResponse(responseCode = "401", description = "Sin sesión", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "413", description = "La imagen supera los 5 MB", content = @Content),
            @ApiResponse(responseCode = "502", description = "Cloudinary no pudo procesar la imagen", content = @Content)
    })
    public ResponseEntity<MapaBalnearioDTO> reemplazar(
            @Parameter(description = "Imagen JPG, PNG o WEBP de hasta 5 MB")
            // Opcional acá para que, si falta, ImagenService responda 400 ("no se recibió ninguna imagen") y no 500
            @RequestPart(value = "imagen", required = false) MultipartFile imagen,
            @Parameter(hidden = true) // descrito en el formulario
            @RequestParam(value = "descripcion", required = false) String descripcion) {
        return ResponseEntity.ok(mapaService.reemplazar(imagen, descripcion));
    }

    @DeleteMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Quitar el mapa", description = "Quita el mapa y lo borra de Cloudinary. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Mapa quitado (Sin contenido de respuesta)", content = @Content),
            @ApiResponse(responseCode = "401", description = "Sin sesión", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "No hay mapa cargado", content = @Content)
    })
    public ResponseEntity<Void> quitar() {
        mapaService.quitar();
        return ResponseEntity.noContent().build();
    }
}
