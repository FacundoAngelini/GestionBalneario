package com.Gestion.MiBalnearioGestion.Galeria.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.EntidadNoEncontradaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.ImagenSubida;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.LimpiezaImagenes;
import com.Gestion.MiBalnearioGestion.Galeria.DTO.ImagenGaleriaDTO;
import com.Gestion.MiBalnearioGestion.Galeria.Entity.ImagenGaleriaEntity;
import com.Gestion.MiBalnearioGestion.Galeria.Mapper.ImagenGaleriaMapper;
import com.Gestion.MiBalnearioGestion.Galeria.Repository.ImagenGaleriaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.modelmapper.ModelMapper;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Reglas de GaleriaService: tope, descripción, portada y limpieza en Cloudinary. Sin base de datos ni Cloudinary. */
class GaleriaServiceTest {

    private ImagenGaleriaRepository repositorio;
    private IImagenService imagenes;
    private LimpiezaImagenes limpieza;
    private GaleriaService servicio;

    private static final MultipartFile ARCHIVO = new MockMultipartFile("imagen", "a.png", "image/png", new byte[]{1});

    @BeforeEach
    void preparar() {
        repositorio = mock(ImagenGaleriaRepository.class);
        imagenes = mock(IImagenService.class);
        limpieza = mock(LimpiezaImagenes.class);
        // Mapper real: el que usa la aplicación (ModelMapper sin configuración)
        servicio = new GaleriaService(repositorio, new ImagenGaleriaMapper(new ModelMapper()), imagenes, limpieza);
        when(repositorio.save(any(ImagenGaleriaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(imagenes.subir(any(), eq(GaleriaService.CARPETA))).thenReturn(new ImagenSubida("https://img/nueva.jpg", "arenadesk/galeria/nueva"));
    }

    private static ImagenGaleriaEntity imagen(String id, boolean portada, int minutosAtras) {
        return ImagenGaleriaEntity.builder()
                .id((long) minutosAtras)
                .publicId(UUID.randomUUID())
                .url("https://img/" + id + ".jpg")
                .idCloudinary("arenadesk/galeria/" + id)
                .portada(portada)
                .fechaSubida(LocalDateTime.now().minusMinutes(minutosAtras))
                .build();
    }

    // ---- Subir ----

    @Test
    void laPrimeraImagenQuedaComoPortada() {
        when(repositorio.count()).thenReturn(0L);

        ImagenGaleriaDTO dto = servicio.subir(ARCHIVO, null);

        assertTrue(dto.getPortada());
        assertEquals("https://img/nueva.jpg", dto.getUrl());
        assertNotNull(dto.getFechaSubida());
        ArgumentCaptor<ImagenGaleriaEntity> guardada = ArgumentCaptor.forClass(ImagenGaleriaEntity.class);
        verify(repositorio).save(guardada.capture());
        assertEquals("arenadesk/galeria/nueva", guardada.getValue().getIdCloudinary());
    }

    @Test
    void lasSiguientesNoSonPortada() {
        when(repositorio.count()).thenReturn(3L);

        assertFalse(servicio.subir(ARCHIVO, null).getPortada());
    }

    @Test
    void laImagenNuevaSeBorraSiLaTransaccionSeRevierte() {
        when(repositorio.count()).thenReturn(1L);

        servicio.subir(ARCHIVO, null);

        InOrder orden = inOrder(imagenes, limpieza, repositorio);
        orden.verify(imagenes).subir(ARCHIVO, "galeria");
        orden.verify(limpieza).borrarSiSeRevierte("arenadesk/galeria/nueva");
        orden.verify(repositorio).save(any());
        verify(limpieza, never()).borrarDespuesDelCommit(anyString());
    }

    @Test
    void conLaGaleriaCompletaNoSeSubeNada() {
        when(repositorio.count()).thenReturn((long) GaleriaService.MAXIMO_IMAGENES);

        DatosInvalidoException ex = assertThrows(DatosInvalidoException.class, () -> servicio.subir(ARCHIVO, null));

        assertTrue(ex.getMessage().contains("20"));
        verifyNoInteractions(imagenes, limpieza);
        verify(repositorio, never()).save(any());
    }

    @Test
    void conUnaMenosDelTopeSePuedeSubir() {
        when(repositorio.count()).thenReturn((long) GaleriaService.MAXIMO_IMAGENES - 1);

        assertDoesNotThrow(() -> servicio.subir(ARCHIVO, null));
    }

    @Test
    void siLaSubidaFallaNoSeGuardaNada() {
        when(repositorio.count()).thenReturn(0L);
        when(imagenes.subir(any(), anyString())).thenThrow(new ImagenExternaException("caído"));

        assertThrows(ImagenExternaException.class, () -> servicio.subir(ARCHIVO, null));

        verify(repositorio, never()).save(any());
        verifyNoInteractions(limpieza);
    }

    @Test
    void laDescripcionSeGuardaSinEspaciosALosCostados() {
        when(repositorio.count()).thenReturn(0L);

        assertEquals("Vista al mar", servicio.subir(ARCHIVO, "   Vista al mar  ").getDescripcion());
    }

    @Test
    void laDescripcionEnBlancoQuedaNula() {
        when(repositorio.count()).thenReturn(0L);

        assertNull(servicio.subir(ARCHIVO, "    ").getDescripcion());
    }

    @Test
    void laDescripcionDe150CaracteresEntra() {
        when(repositorio.count()).thenReturn(0L);
        String justa = "a".repeat(GaleriaService.MAXIMO_DESCRIPCION);

        assertEquals(justa, servicio.subir(ARCHIVO, justa).getDescripcion());
    }

    @Test
    void laDescripcionLargaSeRechazaAntesDeSubir() {
        String larga = "a".repeat(GaleriaService.MAXIMO_DESCRIPCION + 1);

        assertThrows(DatosInvalidoException.class, () -> servicio.subir(ARCHIVO, larga));

        verifyNoInteractions(imagenes, limpieza);
        verify(repositorio, never()).save(any());
    }

    // ---- Quitar ----

    @Test
    void quitarUnaImagenComunNoTocaLaPortada() {
        ImagenGaleriaEntity comun = imagen("comun", false, 5);
        when(repositorio.findByPublicId(comun.getPublicId())).thenReturn(Optional.of(comun));

        servicio.quitar(comun.getPublicId());

        verify(repositorio).delete(comun);
        verify(repositorio, never()).findFirstByPublicIdNotOrderByFechaSubidaAscIdAsc(any());
        verify(repositorio, never()).save(any());
        verify(limpieza).borrarDespuesDelCommit("arenadesk/galeria/comun");
        verifyNoInteractions(imagenes);
    }

    @Test
    void quitarLaPortadaPasaLaPortadaALaMasAntigua() {
        ImagenGaleriaEntity portada = imagen("portada", true, 1);
        ImagenGaleriaEntity antigua = imagen("antigua", false, 60);
        when(repositorio.findByPublicId(portada.getPublicId())).thenReturn(Optional.of(portada));
        when(repositorio.findFirstByPublicIdNotOrderByFechaSubidaAscIdAsc(portada.getPublicId())).thenReturn(Optional.of(antigua));

        servicio.quitar(portada.getPublicId());

        assertTrue(antigua.getPortada());
        verify(repositorio).save(antigua);
        verify(repositorio).delete(portada);
        verify(limpieza).borrarDespuesDelCommit("arenadesk/galeria/portada");
    }

    @Test
    void quitarLaUltimaDejaLaGaleriaVacia() {
        ImagenGaleriaEntity unica = imagen("unica", true, 1);
        when(repositorio.findByPublicId(unica.getPublicId())).thenReturn(Optional.of(unica));
        when(repositorio.findFirstByPublicIdNotOrderByFechaSubidaAscIdAsc(unica.getPublicId())).thenReturn(Optional.empty());

        servicio.quitar(unica.getPublicId());

        verify(repositorio).delete(unica);
        verify(repositorio, never()).save(any());
        verify(limpieza).borrarDespuesDelCommit("arenadesk/galeria/unica");
    }

    @Test
    void quitarUnaInexistenteEs404YNoBorraNada() {
        UUID id = UUID.randomUUID();
        when(repositorio.findByPublicId(id)).thenReturn(Optional.empty());

        EntidadNoEncontradaException ex = assertThrows(EntidadNoEncontradaException.class, () -> servicio.quitar(id));

        assertTrue(ex.getMessage().contains(id.toString()));
        verify(repositorio, never()).delete(any());
        verifyNoInteractions(limpieza, imagenes);
    }

    // ---- Portada ----

    @Test
    void marcarPortadaDesmarcaLaAnterior() {
        ImagenGaleriaEntity anterior = imagen("anterior", true, 60);
        ImagenGaleriaEntity elegida = imagen("elegida", false, 5);
        when(repositorio.findByPublicId(elegida.getPublicId())).thenReturn(Optional.of(elegida));
        when(repositorio.findByPortadaTrue()).thenReturn(List.of(anterior));

        ImagenGaleriaDTO dto = servicio.marcarPortada(elegida.getPublicId());

        assertTrue(dto.getPortada());
        assertFalse(anterior.getPortada());
        assertTrue(elegida.getPortada());
        verify(repositorio).save(anterior);
        verify(repositorio).save(elegida);
        verifyNoInteractions(imagenes, limpieza);
    }

    @Test
    void siHabiaDosPortadasQuedaUnaSola() {
        ImagenGaleriaEntity a = imagen("a", true, 60);
        ImagenGaleriaEntity b = imagen("b", true, 30);
        ImagenGaleriaEntity elegida = imagen("elegida", false, 5);
        when(repositorio.findByPublicId(elegida.getPublicId())).thenReturn(Optional.of(elegida));
        when(repositorio.findByPortadaTrue()).thenReturn(List.of(a, b));

        servicio.marcarPortada(elegida.getPublicId());

        assertFalse(a.getPortada());
        assertFalse(b.getPortada());
        assertTrue(elegida.getPortada());
    }

    @Test
    void marcarLaQueYaEsPortadaNoCambiaNada() {
        ImagenGaleriaEntity portada = imagen("portada", true, 5);
        when(repositorio.findByPublicId(portada.getPublicId())).thenReturn(Optional.of(portada));

        ImagenGaleriaDTO dto = servicio.marcarPortada(portada.getPublicId());

        assertTrue(dto.getPortada());
        verify(repositorio, never()).findByPortadaTrue();
        verify(repositorio, never()).save(any());
    }

    @Test
    void marcarUnaInexistenteEs404() {
        UUID id = UUID.randomUUID();
        when(repositorio.findByPublicId(id)).thenReturn(Optional.empty());

        assertThrows(EntidadNoEncontradaException.class, () -> servicio.marcarPortada(id));
        verify(repositorio, never()).save(any());
    }

    // ---- Listar ----

    @Test
    void listarRespetaElOrdenDelRepositorioYNoExponeElIdDeCloudinary() {
        ImagenGaleriaEntity portada = imagen("portada", true, 1);
        ImagenGaleriaEntity otra = imagen("otra", false, 60);
        portada.setDescripcion("Atardecer");
        when(repositorio.findAllByOrderByPortadaDescFechaSubidaAscIdAsc()).thenReturn(List.of(portada, otra));

        List<ImagenGaleriaDTO> lista = servicio.listar();

        assertEquals(2, lista.size());
        assertEquals(portada.getPublicId(), lista.get(0).getPublicId());
        assertTrue(lista.get(0).getPortada());
        assertEquals("Atardecer", lista.get(0).getDescripcion());
        assertEquals(otra.getPublicId(), lista.get(1).getPublicId());
        assertFalse(lista.get(1).getPortada());
        // El DTO no tiene ningún campo con el id de Cloudinary
        assertTrue(Arrays.stream(ImagenGaleriaDTO.class.getDeclaredFields())
                .noneMatch(c -> c.getName().toLowerCase().contains("cloudinary")));
    }

    @Test
    void listarSinImagenesDevuelveListaVacia() {
        when(repositorio.findAllByOrderByPortadaDescFechaSubidaAscIdAsc()).thenReturn(List.of());

        assertTrue(servicio.listar().isEmpty());
    }
}
