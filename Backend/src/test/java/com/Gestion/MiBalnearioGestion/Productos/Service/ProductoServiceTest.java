package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadExistenteException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Productos.DTO.ProductoDTO;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ECategoriaProducto;
import com.Gestion.MiBalnearioGestion.Productos.Entity.ProductoEntity;
import com.Gestion.MiBalnearioGestion.Productos.Mapper.ProductoMapper;
import com.Gestion.MiBalnearioGestion.Productos.Repository.ProductoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.modelmapper.ModelMapper;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/** Reglas de ProductoService: nombre único, disponibilidad, foto y mensajes de "no encontrado". Sin base de datos ni Cloudinary. */
class ProductoServiceTest {

    private ProductoRepository repositorio;
    private ProductoService servicio;
    private IImagenService imagenes;
    private LimpiezaImagenes limpieza;

    private static final UUID ID = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        repositorio = mock(ProductoRepository.class);
        // Mapper real: el que usa la aplicación (ModelMapper sin configuración)
        imagenes = mock(IImagenService.class);
        limpieza = mock(LimpiezaImagenes.class);
        servicio = new ProductoService(repositorio, new ProductoMapper(new ModelMapper()), imagenes, limpieza);
        when(repositorio.save(any(ProductoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static ProductoDTO dto(String nombre, Boolean disponible) {
        ProductoDTO dto = new ProductoDTO();
        dto.setNombre(nombre);
        dto.setPrecio(3500.0);
        dto.setCategoria(ECategoriaProducto.POSTRES);
        dto.setProductoDisponible(disponible);
        return dto;
    }

    private static ProductoEntity existente(boolean disponible) {
        return ProductoEntity.builder()
                .id(7L).publicId(ID).nombre("Flan").precio(1000.0)
                .categoria(ECategoriaProducto.POSTRES).productoDisponible(disponible)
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

    @Test
    void crearNoCargaNingunCampoDeFoto() {
        // fotoUrl es READ_ONLY en el JSON, pero el DTO podría traerla por código: igual no se guarda
        ProductoDTO conFoto = dto("Flan", true);
        conFoto.setFotoUrl("https://evil/x.jpg");

        servicio.crear(conFoto);

        verify(repositorio).save(argThat(p -> p.getFotoUrl() == null && p.getFotoIdCloudinary() == null));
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

    // ---------- foto ----------

    private static final MultipartFile ARCHIVO = new MockMultipartFile("imagen", "f.png", "image/png", new byte[]{1});
    private static final ImagenSubida NUEVA = new ImagenSubida("https://res.cloudinary.com/x/nueva.png", "arenadesk/productos/nueva");

    private ProductoEntity conFoto(String url, String id) {
        ProductoEntity p = existente(true);
        p.setFotoUrl(url);
        p.setFotoIdCloudinary(id);
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void subirFotoSinFotoPreviaLaGuardaYNoBorraNada() {
        ProductoEntity producto = conFoto(null, null);
        when(imagenes.subir(ARCHIVO, "productos")).thenReturn(NUEVA);

        ProductoDTO resultado = servicio.cambiarFoto(ID, ARCHIVO);

        assertEquals(NUEVA.url(), resultado.getFotoUrl());
        assertEquals(NUEVA.url(), producto.getFotoUrl());
        assertEquals(NUEVA.idCloudinary(), producto.getFotoIdCloudinary());
        verify(limpieza).borrarSiSeRevierte(NUEVA.idCloudinary());
        verify(limpieza, never()).borrarDespuesDelCommit(anyString());
        verify(imagenes, never()).borrar(anyString());
    }

    @Test
    void reemplazarFotoGuardaLaNuevaYBorraLaAnteriorDespuesDelCommit() {
        ProductoEntity producto = conFoto("https://res.cloudinary.com/x/vieja.png", "arenadesk/productos/vieja");
        when(imagenes.subir(ARCHIVO, "productos")).thenReturn(NUEVA);

        servicio.cambiarFoto(ID, ARCHIVO);

        assertEquals(NUEVA.idCloudinary(), producto.getFotoIdCloudinary());
        InOrder orden = inOrder(limpieza, repositorio);
        orden.verify(limpieza).borrarSiSeRevierte(NUEVA.idCloudinary());
        orden.verify(repositorio).save(producto);
        orden.verify(limpieza).borrarDespuesDelCommit("arenadesk/productos/vieja");
        // Nunca se borra en el momento: solo a través de la limpieza tras el commit
        verify(imagenes, never()).borrar(anyString());
    }

    @Test
    void archivoInvalidoNoGuardaNiBorra() {
        ProductoEntity producto = conFoto("https://vieja", "vieja");
        when(imagenes.subir(ARCHIVO, "productos"))
                .thenThrow(new DatosInvalidoException("el archivo no es una imagen JPG, PNG o WEBP", "Imagen"));

        assertThrows(DatosInvalidoException.class, () -> servicio.cambiarFoto(ID, ARCHIVO));

        assertEquals("vieja", producto.getFotoIdCloudinary());
        verify(repositorio, never()).save(any());
        verifyNoInteractions(limpieza);
    }

    @Test
    void falloDeCloudinaryAlSubirDejaElProductoComoEstaba() {
        ProductoEntity producto = conFoto("https://vieja", "vieja");
        when(imagenes.subir(ARCHIVO, "productos")).thenThrow(new ImagenExternaException("caído"));

        assertThrows(ImagenExternaException.class, () -> servicio.cambiarFoto(ID, ARCHIVO));

        assertEquals("https://vieja", producto.getFotoUrl());
        assertEquals("vieja", producto.getFotoIdCloudinary());
        verify(repositorio, never()).save(any());
        verifyNoInteractions(limpieza);
    }

    @Test
    void siFallaElGuardadoLaFotoNuevaQuedaParaBorrarYLaAnteriorNo() {
        conFoto("https://vieja", "vieja");
        when(imagenes.subir(ARCHIVO, "productos")).thenReturn(NUEVA);
        when(repositorio.save(any(ProductoEntity.class))).thenThrow(new RuntimeException("base caída"));

        assertThrows(RuntimeException.class, () -> servicio.cambiarFoto(ID, ARCHIVO));

        // Registrada antes de guardar: si la transacción se revierte, se borra la nueva
        verify(limpieza).borrarSiSeRevierte(NUEVA.idCloudinary());
        verify(limpieza, never()).borrarDespuesDelCommit(anyString());
    }

    @Test
    void quitarFotoLimpiaLosCamposYLaBorraDespuesDelCommit() {
        ProductoEntity producto = conFoto("https://vieja", "vieja");

        servicio.quitarFoto(ID);

        assertNull(producto.getFotoUrl());
        assertNull(producto.getFotoIdCloudinary());
        verify(repositorio).save(producto);
        verify(limpieza).borrarDespuesDelCommit("vieja");
        verifyNoInteractions(imagenes);
    }

    @Test
    void quitarFotoSinFotoDa400YNoLlamaACloudinary() {
        conFoto(null, null);

        assertThrows(DatosInvalidoException.class, () -> servicio.quitarFoto(ID));

        verify(repositorio, never()).save(any());
        verifyNoInteractions(imagenes, limpieza);
    }

    @Test
    void fotoDeProductoInexistenteDa404SinLlamarACloudinary() {
        when(repositorio.findByPublicId(ID)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> servicio.cambiarFoto(ID, ARCHIVO));
        assertThrows(EntidadNoEncontradaException.class, () -> servicio.quitarFoto(ID));

        verifyNoInteractions(imagenes, limpieza);
    }

    @Test
    void elCatalogoDeDisponiblesDevuelveLaUrlDeLaFoto() {
        ProductoEntity producto = existente(true);
        producto.setFotoUrl("https://res.cloudinary.com/x/flan.png");
        producto.setFotoIdCloudinary("arenadesk/productos/flan");
        when(repositorio.findByProductoDisponibleTrueOrderByCategoriaAscNombreAsc()).thenReturn(List.of(producto));

        ProductoDTO dto = servicio.listarDisponibles().get(0);

        assertEquals("https://res.cloudinary.com/x/flan.png", dto.getFotoUrl());
    }
}
