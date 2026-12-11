package com.Gestion.MiBalnearioGestion.Productos.Controller;

import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProducto;
import com.Gestion.MiBalnearioGestion.Productos.Service.IProductoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@RequestMapping("/api/v1/productos")
@RequiredArgsConstructor
@Tag(name = "Producto Controller", description = "Endpoints para el catálogo de productos, filtrado, fotos y disponibilidad. Sin control de stock: un producto está disponible o agotado")
public class ProductoController {

    private final IProductoService productoService;

    @GetMapping("/disponibles")
    @PreAuthorize("permitAll()")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Listar productos disponibles (Público)", description = "Retorna de forma abierta el catálogo de productos disponibles para la venta (los agotados no aparecen), ordenado por categoría y nombre. No requiere autenticación.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Catálogo disponible obtenido con éxito")
    })
    public ResponseEntity<List<ProductoDTO>> listarDisponibles() {
        return ResponseEntity.ok(productoService.listarDisponibles());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'CAJERO', 'MOZO', 'REPARTIDOR')")
    @Operation(summary = "Listar y filtrar todos los productos", description = "Obtiene la lista completa de productos del establecimiento aplicando filtros opcionales por coincidencia parcial de nombre, categoría o estado de disponibilidad.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Listado de productos obtenido con éxito"),
            @ApiResponse(responseCode = "400", description = "Parámetros de consulta con formato incorrecto", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content)
    })
    public ResponseEntity<List<ProductoDTO>> listarTodos(
            @Parameter(description = "Filtrar por coincidencia o coincidencia parcial en el nombre", example = "Licuado") @RequestParam(required = false) String nombre,
            @Parameter(description = "Filtrar por la categoría específica del producto") @RequestParam(required = false) ECategoriaProducto categoria,
            @Parameter(description = "Filtrar según si el producto se encuentra habilitado para la venta") @RequestParam(required = false) Boolean disponible) {
        return ResponseEntity.ok(productoService.listarTodos(nombre, categoria, disponible));
    }

    @GetMapping("/{publicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE', 'CAJERO', 'MOZO', 'REPARTIDOR')")
    @Operation(summary = "Obtener un producto por ID", description = "Recupera la ficha técnica y comercial completa de un producto mediante su UUID público.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto encontrado con éxito"),
            @ApiResponse(responseCode = "400", description = "Formato de UUID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content)
    })
    public ResponseEntity<ProductoDTO> obtenerProducto(
            @Parameter(description = "UUID público del producto a consultar", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId) {
        return ResponseEntity.ok(productoService.buscar(publicId));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Crear un nuevo producto", description = "Registra un producto comercializable configurando su nombre, precio inicial y categoría. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Producto creado con éxito"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada inválidos o JSON mal estructurado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya existe un producto con ese nombre (sin distinguir mayúsculas)", content = @Content)
    })
    public ResponseEntity<ProductoDTO> crear(@Valid @RequestBody ProductoDTO productoNuevo) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productoService.crear(productoNuevo));
    }

    @PutMapping("/{publicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Actualizar un producto existente", description = "Modifica nombre, precio y categoría de un producto mediante su UUID público. La disponibilidad no se cambia acá: se usa dar de baja y reactivar. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto actualizado con éxito"),
            @ApiResponse(responseCode = "400", description = "ID erróneo o cuerpo de la solicitud inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Ya existe otro producto con ese nombre (sin distinguir mayúsculas)", content = @Content)
    })
    public ResponseEntity<ProductoDTO> actualizar(
            @Parameter(description = "UUID público del producto a modificar", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId,
            @Valid @RequestBody ProductoDTO dto) {
        return ResponseEntity.ok(productoService.actualziar(publicId, dto));
    }

    @DeleteMapping("/{publicId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Dar de baja un producto", description = "Marca el producto como agotado mediante su UUID público: deja de aparecer en el catálogo y no se puede pedir. No lo borra de la base. Devuelve una respuesta vacía.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Producto dado de baja con éxito (Sin contenido de respuesta)", content = @Content),
            @ApiResponse(responseCode = "400", description = "Formato de ID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content)
    })
    public ResponseEntity<Void> borrar(
            @Parameter(description = "UUID público del producto a dar de baja", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId) {
        productoService.borrar(publicId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{publicId}/reactivar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Reactivar un producto", description = "Vuelve a marcar como disponible un producto agotado (dado de baja), para que aparezca en el catálogo y se pueda pedir.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Producto reactivado con éxito"),
            @ApiResponse(responseCode = "400", description = "Formato de ID inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content)
    })
    public ResponseEntity<Void> reactivar(
            @Parameter(description = "UUID público del producto a reactivar", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId) {
        productoService.reactivar(publicId);
        return ResponseEntity.ok().build();
    }
    @PutMapping(value = "/{publicId}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Subir o reemplazar la foto de un producto", description = "Recibe una imagen JPG, PNG o WEBP de hasta 5 MB en la parte 'imagen' (multipart/form-data). Si el producto ya tenía foto, la anterior se borra de Cloudinary. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Foto guardada; devuelve el producto con su fotoUrl"),
            @ApiResponse(responseCode = "400", description = "Falta la imagen, no es JPG, PNG o WEBP, o el ID es inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content),
            @ApiResponse(responseCode = "413", description = "La imagen supera los 5 MB", content = @Content),
            @ApiResponse(responseCode = "502", description = "Cloudinary no pudo procesar la imagen", content = @Content)
    })
    public ResponseEntity<ProductoDTO> cambiarFoto(
            @Parameter(description = "UUID público del producto", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId,
            @Parameter(description = "Imagen JPG, PNG o WEBP de hasta 5 MB")
            // Opcional acá para que, si falta, ImagenService responda 400 ("no se recibió ninguna imagen") y no 500
            @RequestPart(value = "imagen", required = false) MultipartFile imagen) {
        return ResponseEntity.ok(productoService.cambiarFoto(publicId, imagen));
    }

    @DeleteMapping("/{publicId}/foto")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    @Operation(summary = "Quitar la foto de un producto", description = "Deja el producto sin foto y borra la imagen de Cloudinary. Requiere rol ADMIN o GERENTE.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Foto quitada (Sin contenido de respuesta)", content = @Content),
            @ApiResponse(responseCode = "400", description = "El producto no tiene foto o el ID es inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Acceso denegado - Rol insuficiente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Producto no encontrado", content = @Content)
    })
    public ResponseEntity<Void> quitarFoto(
            @Parameter(description = "UUID público del producto", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e")
            @PathVariable UUID publicId) {
        productoService.quitarFoto(publicId);
        return ResponseEntity.noContent().build();
    }
}