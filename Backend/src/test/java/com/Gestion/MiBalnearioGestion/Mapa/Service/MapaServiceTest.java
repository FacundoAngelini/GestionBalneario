package com.Gestion.MiBalnearioGestion.Mapa.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Mapa.DTO.MapaBalnearioDTO;
import com.Gestion.MiBalnearioGestion.Mapa.Entity.MapaBalnearioEntity;
import com.Gestion.MiBalnearioGestion.Mapa.Repository.MapaBalnearioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Reglas de MapaService: mapa único, reemplazo, descripción y limpieza en Cloudinary. Sin base de datos ni Cloudinary. */
class MapaServiceTest {

    private MapaBalnearioRepository repositorio;
    private IImagenService imagenes;
    private LimpiezaImagenes limpieza;
    private MapaService servicio;

    private static final MultipartFile ARCHIVO = new MockMultipartFile("imagen", "mapa.png", "image/png", new byte[]{1});

    @BeforeEach
    void preparar() {
        repositorio = mock(MapaBalnearioRepository.class);
        imagenes = mock(IImagenService.class);
        limpieza = mock(LimpiezaImagenes.class);
        servicio = new MapaService(repositorio, imagenes, limpieza);
        when(repositorio.save(any(MapaBalnearioEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(imagenes.subir(any(), eq(MapaService.CARPETA))).thenReturn(new ImagenSubida("https://img/nuevo.jpg", "arenadesk/mapa/nuevo"));
    }

    private static MapaBalnearioEntity mapaActual() {
        return MapaBalnearioEntity.builder()
                .id(MapaBalnearioEntity.ID_UNICO)
                .url("https://img/viejo.jpg")
                .idCloudinary("arenadesk/mapa/viejo")
                .descripcion("Mapa viejo")
                .fechaSubida(LocalDateTime.now().minusDays(3))
                .build();
    }

    // ---- Obtener ----

    @Test
    void sinMapaDevuelveVacio() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.empty());

        assertTrue(servicio.obtener().isEmpty());
    }

    @Test
    void conMapaDevuelveSusDatosSinElIdDeCloudinary() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.of(mapaActual()));

        MapaBalnearioDTO dto = servicio.obtener().orElseThrow();

        assertEquals("https://img/viejo.jpg", dto.url());
        assertEquals("Mapa viejo", dto.descripcion());
        assertNotNull(dto.fechaSubida());
    }

    // ---- Reemplazar ----

    @Test
    void elPrimerMapaSeGuardaConElIdUnico() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.empty());

        MapaBalnearioDTO dto = servicio.reemplazar(ARCHIVO, "  Plano de pasillos  ");

        assertEquals("https://img/nuevo.jpg", dto.url());
        assertEquals("Plano de pasillos", dto.descripcion());
        ArgumentCaptor<MapaBalnearioEntity> guardado = ArgumentCaptor.forClass(MapaBalnearioEntity.class);
        verify(repositorio).save(guardado.capture());
        assertEquals(MapaBalnearioEntity.ID_UNICO, guardado.getValue().getId());
        assertEquals("arenadesk/mapa/nuevo", guardado.getValue().getIdCloudinary());
        verify(limpieza, never()).borrarDespuesDelCommit(anyString());
    }

    @Test
    void reemplazarBorraElAnteriorRecienDespuesDelCommit() {
        MapaBalnearioEntity actual = mapaActual();
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.of(actual));

        MapaBalnearioDTO dto = servicio.reemplazar(ARCHIVO, null);

        assertEquals("https://img/nuevo.jpg", dto.url());
        assertNull(dto.descripcion());
        verify(limpieza).borrarDespuesDelCommit("arenadesk/mapa/viejo");
        // Se actualiza la misma fila: no aparece un segundo mapa
        verify(repositorio).save(same(actual));
        assertEquals("arenadesk/mapa/nuevo", actual.getIdCloudinary());
    }

    @Test
    void elMapaNuevoSeBorraSiLaTransaccionSeRevierte() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.empty());

        servicio.reemplazar(ARCHIVO, null);

        InOrder orden = inOrder(imagenes, limpieza, repositorio);
        orden.verify(imagenes).subir(ARCHIVO, "mapa");
        orden.verify(limpieza).borrarSiSeRevierte("arenadesk/mapa/nuevo");
        orden.verify(repositorio).save(any());
    }

    @Test
    void conDescripcionLargaNoSeSubeNada() {
        String larga = "a".repeat(MapaService.MAXIMO_DESCRIPCION + 1);

        assertThrows(DatosInvalidoException.class, () -> servicio.reemplazar(ARCHIVO, larga));

        verifyNoInteractions(imagenes, limpieza);
        verify(repositorio, never()).save(any());
    }

    @Test
    void conDescripcionDeLargoMaximoSePuedeSubir() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.empty());
        String justa = "a".repeat(MapaService.MAXIMO_DESCRIPCION);

        assertEquals(justa, servicio.reemplazar(ARCHIVO, justa).descripcion());
    }

    @Test
    void siLaSubidaFallaElMapaAnteriorQuedaIntacto() {
        MapaBalnearioEntity actual = mapaActual();
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.of(actual));
        when(imagenes.subir(any(), anyString())).thenThrow(new ImagenExternaException("caído"));

        assertThrows(ImagenExternaException.class, () -> servicio.reemplazar(ARCHIVO, null));

        verify(repositorio, never()).save(any());
        verifyNoInteractions(limpieza);
        assertEquals("arenadesk/mapa/viejo", actual.getIdCloudinary());
    }

    // ---- Quitar ----

    @Test
    void quitarBorraElMapaYLaImagenDespuesDelCommit() {
        MapaBalnearioEntity actual = mapaActual();
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.of(actual));

        servicio.quitar();

        verify(repositorio).delete(actual);
        verify(limpieza).borrarDespuesDelCommit("arenadesk/mapa/viejo");
    }

    @Test
    void quitarSinMapaEsNoEncontrado() {
        when(repositorio.findById(MapaBalnearioEntity.ID_UNICO)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> servicio.quitar());

        verify(repositorio, never()).delete(any());
        verifyNoInteractions(limpieza);
    }
}
