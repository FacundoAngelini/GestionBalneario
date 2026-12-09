package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ConfiguracionTemporadaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ConfgTemporadaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Cambiar la temporada: no puede dejar afuera reservas pendientes o confirmadas.
 * Sin base de datos: la consulta de reservas fuera de rango se prueba a mano contra MySQL.
 */
@ExtendWith(MockitoExtension.class)
class TemporadaServicioTest {

    private static final LocalDate INICIO = LocalDate.of(2027, 12, 1);
    private static final LocalDate FIN = LocalDate.of(2028, 3, 31);
    private static final List<EReservaEstado> ACTIVOS = List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA);

    @Mock private ConfgTemporadaRepository configRepository;
    @Mock private ReservaRepository reservaRepository;

    @InjectMocks private TemporadaServicio servicio;

    @Test
    void finAnteriorAlInicioDa400YNoGuarda() {
        assertThrows(DatosInvalidoException.class, () -> servicio.guardar(FIN, INICIO));
        verifyNoInteractions(reservaRepository);
        verify(configRepository, never()).save(any());
    }

    @Test
    void conReservasActivasFueraDelRangoNoGuarda() {
        when(reservaRepository.contarFueraDeRango(INICIO, FIN, ACTIVOS)).thenReturn(3L);

        AccionInvalidaException ex = assertThrows(AccionInvalidaException.class, () -> servicio.guardar(INICIO, FIN));

        assertTrue(ex.getMessage().startsWith("3 reservas"), ex.getMessage());
        verify(configRepository, never()).save(any());
    }

    @Test
    void conUnaSolaReservaFueraElMensajeVaEnSingular() {
        when(reservaRepository.contarFueraDeRango(INICIO, FIN, ACTIVOS)).thenReturn(1L);

        AccionInvalidaException ex = assertThrows(AccionInvalidaException.class, () -> servicio.guardar(INICIO, FIN));

        assertTrue(ex.getMessage().startsWith("1 reserva pendiente o confirmada quedaría"), ex.getMessage());
    }

    @Test
    void sinReservasFueraGuardaUnaConfiguracionNuevaConLasFechas() {
        when(reservaRepository.contarFueraDeRango(INICIO, FIN, ACTIVOS)).thenReturn(0L);
        when(configRepository.findFirstByOrderByIdDesc()).thenReturn(Optional.of(ConfiguracionTemporadaEntity.builder()
                .id(1L).inicioTemporada(LocalDate.of(2026, 12, 1)).fin_temporada(LocalDate.of(2027, 3, 31)).build()));
        when(configRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ConfiguracionTemporadaEntity guardada = servicio.guardar(INICIO, FIN);

        assertNull(guardada.getId(), "Se crea una fila nueva: la anterior queda como historial");
        assertEquals(INICIO, guardada.getInicioTemporada());
        assertEquals(FIN, guardada.getFin_temporada());
    }

    @Test
    void laPrimeraTemporadaSeGuardaAunqueNoHayaAnterior() {
        when(reservaRepository.contarFueraDeRango(INICIO, INICIO, ACTIVOS)).thenReturn(0L);
        when(configRepository.findFirstByOrderByIdDesc()).thenReturn(Optional.empty());
        when(configRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Inicio y fin el mismo día: es válido
        assertDoesNotThrow(() -> servicio.guardar(INICIO, INICIO));
        verify(configRepository).save(any());
    }
}
