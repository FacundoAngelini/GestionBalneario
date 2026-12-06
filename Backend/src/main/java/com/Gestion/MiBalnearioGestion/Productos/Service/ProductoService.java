package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProdcuto;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import com.Gestion.MiBalnearioGestion.Productos.Mapper.ProductoMapper;
import com.Gestion.MiBalnearioGestion.Productos.Repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.PredicateSpecification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductoService  implements IProductoService {

    private final ProductoRepository productoRepository;

    private final ProductoMapper productoMapper;

    private final IImagenService imagenService;

    private final LimpiezaImagenes limpiezaFotos;

    /** Subcarpeta de Cloudinary para las fotos de productos. */
    static final String CARPETA_FOTOS = "productos";

    @Transactional(readOnly = true)
    @Override
    public List<ProductoDTO> listarTodos(String nombre,
                                         ECategoriaProdcuto categoria,
                                         Boolean disponible) {

        PredicateSpecification<ProductoEntity> spec =
                PredicateSpecification.allOf(
                        ProductoSpecification.categoriaIgual(categoria),
                        ProductoSpecification.nombreContiene(nombre),
                        ProductoSpecification.disponibleIgual(disponible)
                );
        return productoRepository.findAll(spec)
                .stream()
                .map(productoMapper::convertToDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public List<ProductoDTO> listarDisponibles (){ //este metodo es para que los clientes sepan los productos que pueden pedir y esta disponibles
        return productoRepository.findByProductoDisponibleTrueOrderByCategoriaAscNombreAsc()
                .stream()
                .map(productoMapper::convertToDTO)
                .toList();
    }

    @Transactional
    @Override
    public ProductoDTO crear(ProductoDTO dto)
    {
        // El nombre ya llega recortado (ProductoDTO.setNombre); "Café" y "café" cuentan como el mismo
        if (productoRepository.existsByNombreIgnoreCase(dto.getNombre())) {
            throw new EntidadExistenteException("Ya existe un producto con el nombre '" + dto.getNombre() + "'", "ProductoEntity");
        }

        ProductoEntity producto = productoMapper.convertToEntity(dto,ProductoEntity.class);
        // La foto se carga solo con PUT /productos/{id}/foto
        producto.setFotoUrl(null);
        producto.setFotoIdCloudinary(null);
        // Si no se indica, el producto nuevo queda disponible
        if (producto.getProductoDisponible() == null) {
            producto.setProductoDisponible(true);
        }

        return productoMapper.convertToDTO(productoRepository.save(producto));
    }

    @Transactional
    @Override
    public void borrar (UUID publicId)
    {
        ProductoEntity buscado = buscarEntidad(publicId);

        if (!buscado.getProductoDisponible()) {
            throw new DatosInvalidoException("El producto ya se encuentra dado de baja","ProductoEntity");
        }

        buscado.setProductoDisponible(false);
        productoRepository.save(buscado);
    }

    @Transactional
    @Override
    public ProductoDTO actualziar (UUID publicId, ProductoDTO dto) {
        ProductoEntity producto = buscarEntidad(publicId);

        if (productoRepository.existsByNombreIgnoreCaseAndPublicIdNot(dto.getNombre(), publicId)) {
            throw new EntidadExistenteException("Ya existe otro producto con el nombre '" + dto.getNombre() + "'", "ProductoEntity");
        }

        // Solo los datos comerciales: la disponibilidad se cambia con dar de baja y reactivar
        producto.setNombre(dto.getNombre());
        producto.setPrecio(dto.getPrecio());
        producto.setCategoria(dto.getCategoria());

        return productoMapper.convertToDTO(productoRepository.save(producto));
    }

    @Transactional(readOnly = true)
    @Override
    public ProductoDTO buscar (UUID publicId)
    {
        return productoMapper.convertToDTO(buscarEntidad(publicId));
    }

    @Transactional
    @Override
    public void reactivar(UUID publicId) {
        ProductoEntity buscado = buscarEntidad(publicId);
        if (buscado.getProductoDisponible()) {
            throw new DatosInvalidoException("El producto ya se encuentra activo y disponible", "ProductoEntity");
        }
        buscado.setProductoDisponible(true);
        productoRepository.save(buscado);
    }

    @Transactional
    @Override
    public ProductoDTO cambiarFoto(UUID publicId, MultipartFile archivo) {
        ProductoEntity producto = buscarEntidad(publicId);
        String anterior = producto.getFotoIdCloudinary();

        // Valida y sube; si el archivo no sirve o Cloudinary falla, no se toca el producto
        ImagenSubida subida = imagenService.subir(archivo, CARPETA_FOTOS);
        limpiezaFotos.borrarSiSeRevierte(subida.idCloudinary());

        producto.setFotoUrl(subida.url());
        producto.setFotoIdCloudinary(subida.idCloudinary());
        ProductoDTO actualizado = productoMapper.convertToDTO(productoRepository.save(producto));

        if (anterior != null) {
            limpiezaFotos.borrarDespuesDelCommit(anterior);
        }
        return actualizado;
    }

    @Transactional
    @Override
    public void quitarFoto(UUID publicId) {
        ProductoEntity producto = buscarEntidad(publicId);
        String anterior = producto.getFotoIdCloudinary();
        if (anterior == null) {
            throw new DatosInvalidoException("El producto no tiene foto", "ProductoEntity");
        }

        producto.setFotoUrl(null);
        producto.setFotoIdCloudinary(null);
        productoRepository.save(producto);

        limpiezaFotos.borrarDespuesDelCommit(anterior);
    }

    private ProductoEntity buscarEntidad(UUID publicId) {
        return productoRepository.findByPublicId(publicId)
                .orElseThrow(() -> new EntidadNoEncontradaException("No se encontró el producto con id " + publicId, "ProductoEntity"));
    }
}
