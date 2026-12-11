package com.Gestion.MiBalnearioGestion.Galeria.Controller;

import com.Gestion.MiBalnearioGestion.Galeria.DTO.ImagenGaleriaDTO;
import com.Gestion.MiBalnearioGestion.Galeria.Service.IGaleriaService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/galeria")
@RequiredArgsConstructor
@Tag(name = "Galeria Controller", description = "Galería pública de imágenes del balneario")
public class GaleriaController {

    private final IGaleriaService galeriaService;

    // SecurityConfig abre solo el GET de esta ruta; el resto pide sesión
    @GetMapping
    @PreAuthorize("permitAll()")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Listar la galería (Público)", description = "Devuelve las imágenes de la galería: la portada primero y después por orden de subida. No requiere autenticación.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Galería obtenida con éxito")
    })
    public ResponseEntity<List<ImagenGaleriaDTO>> listar() {
        return ResponseEntity.ok(galeriaService.listar());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Subir una imagen a la galería", description = "Recibe una imagen JPG, PNG o WEBP de hasta 5 MB en la parte 'imagen' y una descripción opcional de hasta 150 caracteres en la parte 'descripcion' (multipart/form-data). La galería admite hasta 20 imágenes; la primera queda como portada. Requiere rol ADMIN o GERENTE.",
            // springdoc pondría los textos en la URL: van en el formulario, junto con la imagen
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @Content(
                    mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                    schema = @Schema(types = "object", requiredProperties = {"imagen"}),
                    schemaProperties = {
                            @SchemaProperty(name = "imagen", schema = @Schema(types = "string", format = "binary", description = "Imagen JPG, PNG o WEBP de hasta 5 MB")),
                            @SchemaProperty(name = "descripcion", schema = @Schema(types = "string", maxLength = 150, description = "Texto alternativo opcional, hasta 150 caracteres", example = "Vista de las carpas al atardecer"))
                    })))
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Imagen agregada"),
            @ApiResponse(responseCode = "400", description = "Falta la imagen, no es JPG, PNG o WEBP, la descripción es muy larga o la galería está completa", content = @Content),
            @ApiResponse(responseCode = "401", description = "Sin sesión", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "413", description = "La imagen supera los 5 MB", content = @Content),
            @ApiResponse(responseCode = "502", description = "Cloudinary no pudo procesar la imagen", content = @Content)
    })
    public ResponseEntity<ImagenGaleriaDTO> subir(
            @Parameter(description = "Imagen JPG, PNG o WEBP de hasta 5 MB")
            // Opcional acá para que, si falta, ImagenService responda 400 ("no se recibió ninguna imagen") y no 500
            @RequestPart(value = "imagen", required = false) MultipartFile imagen,
            @Parameter(hidden = true) // descrito en el formulario
            @RequestParam(value = "descripcion", required = false) String descripcion) {
        return ResponseEntity.status(HttpStatus.CREATED).body(galeriaService.subir(imagen, descripcion));
    }

    @DeleteMapping("/{publicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Quitar una imagen de la galería", description = "Quita la imagen y la borra de Cloudinary. Si era la portada, la portada pasa a la imagen más antigua. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Imagen quitada (Sin contenido de respuesta)", content = @Content),
            @ApiResponse(responseCode = "400", description = "ID inválido", content = @Content),
            @ApiResponse(responseCode = "401", description = "Sin sesión", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Imagen no encontrada", content = @Content)
    })
    public ResponseEntity<Void> quitar(
            @Parameter(description = "UUID público de la imagen", example = "c3d4e5f6-a7b8-9c0d-1e2f-3a4b5c6d7e8f")
            @PathVariable UUID publicId) {
        galeriaService.quitar(publicId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{publicId}/portada")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Marcar una imagen como portada", description = "La imagen pasa a ser la portada y la anterior deja de serlo. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Portada cambiada; devuelve la imagen"),
            @ApiResponse(responseCode = "400", description = "ID inválido", content = @Content),
            @ApiResponse(responseCode = "401", description = "Sin sesión", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Imagen no encontrada", content = @Content)
    })
    public ResponseEntity<ImagenGaleriaDTO> marcarPortada(
            @Parameter(description = "UUID público de la imagen", example = "c3d4e5f6-a7b8-9c0d-1e2f-3a4b5c6d7e8f")
            @PathVariable UUID publicId) {
        return ResponseEntity.ok(galeriaService.marcarPortada(publicId));
    }
}
