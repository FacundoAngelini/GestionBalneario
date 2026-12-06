package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProdcuto;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface IProductoService {

    ProductoDTO crear(ProductoDTO dto);

    void borrar (UUID publicId);

    ProductoDTO actualziar (UUID publicId, ProductoDTO dto);

    ProductoDTO buscar (UUID publicId);

    void reactivar(UUID publicId);

    /** Sube la foto del producto o reemplaza la que tenía (la anterior se borra de Cloudinary tras el commit). */
    ProductoDTO cambiarFoto(UUID publicId, MultipartFile archivo);

    /** Quita la foto del producto y la borra de Cloudinary tras el commit. */
    void quitarFoto(UUID publicId);

    List<ProductoDTO> listarDisponibles ();

    List<ProductoDTO> listarTodos(String nombre,
                                  ECategoriaProdcuto categoria,
                                  Boolean disponible);
}
