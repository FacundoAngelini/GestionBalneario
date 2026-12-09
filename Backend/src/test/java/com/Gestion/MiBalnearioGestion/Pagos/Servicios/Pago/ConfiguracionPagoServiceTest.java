package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Pagos.DTOs.ConfiguracionPagoDTO;
import com.Gestion.MiBalnearioGestion.Pagos.Entity.ConfiguracionPagoEntity;
import com.Gestion.MiBalnearioGestion.Pagos.Repository.IConfiguracionPagoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** El descuento por efectivo va entre 0 y 50 %. Sin base de datos. */
@ExtendWith(MockitoExtension.class)
class ConfiguracionPagoServiceTest {

    @Mock private IConfiguracionPagoRepository repositorio;

    @InjectMocks private ConfiguracionPagoService servicio;

    @ParameterizedTest(name = "acepta {0} %")
    @ValueSource(doubles = {0.0, 12.5, 50.0})
    void aceptaLosValoresDentroDelRangoYLosGuarda(double porcentaje) {
        ConfiguracionPagoEntity config = ConfiguracionPagoEntity.builder().id(1L).descuentoEfectivo(10.0).build();
        when(repositorio.findAll()).thenReturn(List.of(config));

        ConfiguracionPagoDTO dto = servicio.actualizarDescuentoEfectivo(porcentaje);

        assertEquals(porcentaje, dto.descuentoEfectivo());
        assertEquals(porcentaje, config.getDescuentoEfectivo());
    }

    @ParameterizedTest(name = "rechaza {0} %")
    @ValueSource(doubles = {-0.5, 50.5, 100.0})
    void rechazaLosValoresFueraDelRangoSinTocarLaConfiguracion(double porcentaje) {
        assertThrows(DatosInvalidoException.class, () -> servicio.actualizarDescuentoEfectivo(porcentaje));
        verifyNoInteractions(repositorio);
    }

    @Test
    void sinConfiguracionLaCreaSinDescuento() {
        when(repositorio.findAll()).thenReturn(List.of());
        when(repositorio.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assertEquals(0.0, servicio.obtener().getDescuentoEfectivo());
    }
}
