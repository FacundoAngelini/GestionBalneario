package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProdcuto;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import com.Gestion.MiBalnearioGestion.Productos.Mapper.ProductoMapper;
import com.Gestion.MiBalnearioGestion.Productos.Repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.modelmapper.ModelMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Reglas de ProductoService: nombre único, disponibilidad y mensajes de "no encontrado". Sin base de datos. */
class ProductoServiceTest {

    private ProductoRepository repositorio;
    private ProductoService servicio;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        repositorio = mock(ProductoRepository.class);
        // Mapper real: el que usa la aplicación (ModelMapper sin configuración)
        servicio = new ProductoService(repositorio, new ProductoMapper(new ModelMapper()));
        when(repositorio.save(any(ProductoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static ProductoDTO dto(String nombre, Boolean disponible) {
        ProductoDTO dto = new ProductoDTO();
        dto.setNombre(nombre);
        dto.setPrecio(3500.0);
        dto.setCategoria(ECategoriaProdcuto.POSTRES);
        dto.setProductoDisponible(disponible);
        return dto;
    }

    private static ProductoEntity existente(boolean disponible) {
        return ProductoEntity.builder()
                .id(7L).publicId(ID).nombre("Flan").precio(1000.0)
                .categoria(ECategoriaProdcuto.POSTRES).productoDisponible(disponible)
                .build();
    }

    // ---------- crear ----------

    @Test
    void crearConNombreRepetidoSinDistinguirMayusculasDa409YNoGuarda() {
        when(repositorio.existsByNombreIgnoreCase("flan")).thenReturn(true);

        assertThrows(EntidadExistenteException.class, () -> servicio.crear(dto("flan", true)));
        verify(repositorio, never()).save(any());
    }

    @Test
    void crearSinIndicarDisponibilidadLoDejaDisponible() {
        ProductoDTO creado = servicio.crear(dto("Flan", null));

        assertTrue(creado.getProductoDisponible());
    }

    @Test
    void crearRespetaLaDisponibilidadIndicada() {
        assertFalse(servicio.crear(dto("Flan", false)).getProductoDisponible());
    }

    // ---------- actualizar ----------

    @Test
    void actualizarConElNombreDeOtroProductoDa409YNoGuarda() {
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.of(existente(true)));
        when(repositorio.existsByNombreIgnoreCaseAndPublicIdNot("Licuado", ID)).thenReturn(true);

        assertThrows(EntidadExistenteException.class, () -> servicio.actualziar(ID, dto("Licuado", true)));
        verify(repositorio, never()).save(any());
    }

    @Test
    void actualizarConSuPropioNombreCambiandoMayusculasGuarda() {
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.of(existente(true)));
        // El repositorio excluye al propio producto: no hay otro con ese nombre
        when(repositorio.existsByNombreIgnoreCaseAndPublicIdNot("FLAN", ID)).thenReturn(false);

        ProductoDTO actualizado = servicio.actualziar(ID, dto("FLAN", true));

        assertEquals("FLAN", actualizado.getNombre());
        assertEquals(3500.0, actualizado.getPrecio());
    }

    @Test
    void actualizarNoCambiaLaDisponibilidadNiLosIds() {
        ProductoEntity producto = existente(true);
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.of(producto));

        servicio.actualziar(ID, dto("Flan", false));

        assertTrue(producto.getProductoDisponible());
        assertEquals(7L, producto.getId());
        assertEquals(ID, producto.getPublicId());
    }

    @Test
    void actualizarUnAgotadoNoLoReactiva() {
        ProductoEntity producto = existente(false);
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.of(producto));

        servicio.actualziar(ID, dto("Flan", true));

        assertFalse(producto.getProductoDisponible());
    }

    // ---------- no encontrado ----------

    @Test
    void elMensajeDeNoEncontradoIncluyeElId() {
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.empty());

        for (Runnable llamada : List.<Runnable>of(
                () -> servicio.buscar(ID),
                () -> servicio.borrar(ID),
                () -> servicio.reactivar(ID),
                () -> servicio.actualziar(ID, dto("Flan", true)))) {
            EntidadNoEncontradaException ex = assertThrows(EntidadNoEncontradaException.class, llamada::run);
            assertTrue(ex.getMessage().contains(ID.toString()), ex.getMessage());
        }
    }

    // ---------- catálogo ----------

    @Test
    void listarDisponiblesUsaLaConsultaOrdenada() {
        when(repositorio.findByProductoDisponibleTrueOrderByCategoriaAscNombreAsc()).thenReturn(List.of(existente(true)));

        assertEquals(1, servicio.listarDisponibles().size());
        verify(repositorio).findByProductoDisponibleTrueOrderByCategoriaAscNombreAsc();
    }
}
