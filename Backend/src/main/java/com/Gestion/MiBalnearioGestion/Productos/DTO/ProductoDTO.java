package com.Gestion.MiBalnearioGestion.Productos.DTO;

import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProducto;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;
@Getter
@Setter
@NoArgsConstructor
@ToString
@Schema(description = "DTO que representa un producto comercializable dentro del establecimiento")
public class ProductoDTO {

    // Lo genera el backend: se devuelve en las respuestas y se ignora si viene en el cuerpo
    @Schema(description = "UUID público único del producto", example = "b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e", accessMode = Schema.AccessMode.READ_ONLY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private UUID publicId;

    // Mensajes iguales a los del formulario del frontend
    @Schema(description = "Nombre comercial o denominación del producto (de 2 a 100 caracteres, sin espacios al principio ni al final)", example = "Licuado de Frutilla con Leche")
    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 2, message = "El nombre debe tener al menos 2 caracteres.")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.")
    private String nombre;

    @Schema(description = "Precio unitario de venta al público (mayor a 0)", example = "3500.00")
    @NotNull(message = "El precio es obligatorio.")
    @DecimalMin(value = "0.01", message = "El precio debe ser mayor a 0.")
    private Double precio;

    @Schema(description = "Categoría a la que pertenece el producto", implementation = ECategoriaProducto.class)
    @NotNull
    private ECategoriaProducto categoria;

    @Schema(description = "Disponible para la venta (true) o agotado (false). Al crear, si no se envía, el producto queda disponible. "
            + "Al editar se ignora: se cambia con dar de baja y reactivar.", example = "true")
    private Boolean productoDisponible;

    // La pone el backend al subir la foto (PUT /productos/{id}/foto): se ignora si viene en el cuerpo
    @Schema(description = "URL https de la foto del producto, o null si no tiene", example = "https://res.cloudinary.com/demo/image/upload/v1/arenadesk/productos/abc.jpg", accessMode = Schema.AccessMode.READ_ONLY)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String fotoUrl;

    // Jackson 3 arma el DTO con este constructor (lee los nombres de los parámetros) y no con el setter:
    // por eso el recorte está en los dos
    public ProductoDTO(UUID publicId, String nombre, Double precio, ECategoriaProducto categoria, Boolean productoDisponible) {
        this.publicId = publicId;
        setNombre(nombre);
        this.precio = precio;
        this.categoria = categoria;
        this.productoDisponible = productoDisponible;
    }

    // Se recorta al recibirlo, así la validación de largo y la búsqueda de duplicados usan el nombre limpio
    public void setNombre(String nombre) {
        this.nombre = nombre == null ? null : nombre.trim();
    }
}
