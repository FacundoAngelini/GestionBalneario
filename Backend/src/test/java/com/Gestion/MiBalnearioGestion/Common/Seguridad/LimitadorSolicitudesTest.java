package com.Gestion.MiBalnearioGestion.Common.Seguridad;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

/** Ventanas fijas del límite de recuperación: 2 por IP cada 15 min y 3 por destino por hora (valores de prueba). */
class LimitadorSolicitudesTest {

    /** Reloj que se puede adelantar a mano. */
    static class RelojFalso extends Clock {
        private Instant ahora = Instant.parse("2026-12-03T10:00:00Z");
        void adelantar(Duration d) { ahora = ahora.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private RelojFalso reloj;
    private LimitadorSolicitudes limitador;

    @BeforeEach
    void preparar() {
        reloj = new RelojFalso();
        limitador = new LimitadorSolicitudes(reloj, 2, 15, 3, 60);
    }

    @Test
    void springPuedeCrearElBeanConLosValoresPorDefecto() {
        // Como al levantar la aplicación: Spring elige el constructor y resuelve los @Value por defecto.
        try (AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext(LimitadorSolicitudes.class)) {
            LimitadorSolicitudes deSpring = contexto.getBean(LimitadorSolicitudes.class);

            for (int i = 1; i <= 5; i++) {
                int n = i;
                assertDoesNotThrow(() -> deSpring.verificarRecuperacion("9.9.9.9", "u" + n + "@x.com"));
            }
            assertThrows(DemasiadasSolicitudesException.class,
                    () -> deSpring.verificarRecuperacion("9.9.9.9", "u6@x.com"));
        }
    }

    @Test
    void dejaPasarHastaElMaximoPorIpYRechazaLaSiguiente() {
        limitador.verificarRecuperacion("1.1.1.1", "a@x.com");
        limitador.verificarRecuperacion("1.1.1.1", "b@x.com");

        DemasiadasSolicitudesException ex = assertThrows(DemasiadasSolicitudesException.class,
                () -> limitador.verificarRecuperacion("1.1.1.1", "c@x.com"));
        assertEquals(15 * 60, ex.getSegundosParaReintentar());
    }

    @Test
    void lasIpsSonIndependientes() {
        limitador.verificarRecuperacion("1.1.1.1", "a@x.com");
        limitador.verificarRecuperacion("1.1.1.1", "b@x.com");

        assertDoesNotThrow(() -> limitador.verificarRecuperacion("2.2.2.2", "c@x.com"));
    }

    @Test
    void elDestinoSeLimitaAunqueCambieLaIpYSinDistinguirMayusculas() {
        limitador.verificarRecuperacion("1.1.1.1", "a@x.com");
        limitador.verificarRecuperacion("2.2.2.2", "A@X.com");
        limitador.verificarRecuperacion("3.3.3.3", " a@x.com ");

        assertThrows(DemasiadasSolicitudesException.class,
                () -> limitador.verificarRecuperacion("4.4.4.4", "a@x.com"));
    }

    @Test
    void alVencerLaVentanaSeReinicia() {
        limitador.verificarRecuperacion("1.1.1.1", "a@x.com");
        limitador.verificarRecuperacion("1.1.1.1", "b@x.com");
        reloj.adelantar(Duration.ofMinutes(10));
        DemasiadasSolicitudesException ex = assertThrows(DemasiadasSolicitudesException.class,
                () -> limitador.verificarRecuperacion("1.1.1.1", "c@x.com"));
        assertEquals(5 * 60, ex.getSegundosParaReintentar());

        reloj.adelantar(Duration.ofMinutes(5));

        assertDoesNotThrow(() -> limitador.verificarRecuperacion("1.1.1.1", "d@x.com"));
    }

    @Test
    void laLimpiezaBorraSoloLasVentanasVencidas() {
        limitador.verificarRecuperacion("1.1.1.1", "a@x.com"); // ip (15 min) + destino (60 min)
        assertEquals(2, limitador.cantidadDeClaves());

        reloj.adelantar(Duration.ofMinutes(20));
        limitador.limpiarVencidas();
        assertEquals(1, limitador.cantidadDeClaves()); // queda la del destino

        reloj.adelantar(Duration.ofMinutes(45));
        limitador.limpiarVencidas();
        assertEquals(0, limitador.cantidadDeClaves());
    }

    @Test
    void laReactivacionTieneContadoresPropios() {
        // Agotar la recuperación de la IP no frena la reactivación, y al revés
        limitador.verificarRecuperacion("4.4.4.4", "a@x.com");
        limitador.verificarRecuperacion("4.4.4.4", "b@x.com");
        assertThrows(DemasiadasSolicitudesException.class, () -> limitador.verificarRecuperacion("4.4.4.4", "c@x.com"));

        assertDoesNotThrow(() -> limitador.verificarReactivacion("4.4.4.4", "mgomez"));
        assertDoesNotThrow(() -> limitador.verificarReactivacion("4.4.4.4", "otro"));
        assertThrows(DemasiadasSolicitudesException.class, () -> limitador.verificarReactivacion("4.4.4.4", "tercero"));
    }

    @Test
    void laReactivacionLimitaPorUsuarioSinDistinguirMayusculas() {
        limitador.verificarReactivacion("5.5.5.1", "MGomez");
        limitador.verificarReactivacion("5.5.5.2", "mgomez ");
        limitador.verificarReactivacion("5.5.5.3", "mgomez");
        assertThrows(DemasiadasSolicitudesException.class, () -> limitador.verificarReactivacion("5.5.5.4", "mgomez"));
    }
}
