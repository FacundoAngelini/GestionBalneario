package com.Gestion.MiBalnearioGestion.Common.Seguridad;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/** Intentos fallidos del login: 3 por usuario y 5 por IP cada 15 minutos (valores de prueba). */
class LimitadorLoginTest {

    private LimitadorSolicitudesTest.RelojFalso reloj;
    private LimitadorLogin limitador;

    @BeforeEach
    void preparar() {
        reloj = new LimitadorSolicitudesTest.RelojFalso();
        limitador = new LimitadorLogin(reloj, 3, 5, 15);
    }

    private void fallar(String ip, String usuario, int veces) {
        for (int i = 0; i < veces; i++) {
            limitador.verificar(ip, usuario);
            limitador.registrarFallido(ip, usuario);
        }
    }

    @Test
    void springPuedeCrearElBeanConLosValoresPorDefecto() {
        try (AnnotationConfigApplicationContext contexto = new AnnotationConfigApplicationContext(LimitadorLogin.class)) {
            LimitadorLogin deSpring = contexto.getBean(LimitadorLogin.class);
            for (int i = 0; i < 5; i++) deSpring.registrarFallido("9.9.9.9", "mgomez");
            DemasiadasSolicitudesException ex = assertThrows(DemasiadasSolicitudesException.class,
                    () -> deSpring.verificar("9.9.9.9", "mgomez"));
            // Reloj real: entre registrar y verificar pudo pasar un segundo
            assertTrue(ex.getSegundosParaReintentar() >= 15 * 60 - 2 && ex.getSegundosParaReintentar() <= 15 * 60,
                    "unos 15 minutos: " + ex.getSegundosParaReintentar());
        }
    }

    @Test
    void losIngresosCorrectosNoCuentan() {
        // Solo se llama a verificar (y a registrarExitoso): nunca se bloquea
        for (int i = 0; i < 50; i++) {
            limitador.verificar("1.1.1.1", "u" + i);
            limitador.registrarExitoso("u" + i);
        }
        assertDoesNotThrow(() -> limitador.verificar("1.1.1.1", "otro"));
    }

    @Test
    void bloqueaAlUsuarioTrasElMaximoDeFallidosAunqueCambieLaIp() {
        limitador.registrarFallido("1.1.1.1", "mgomez");
        limitador.registrarFallido("1.1.1.2", "mgomez");
        limitador.registrarFallido("1.1.1.3", "MGomez ");

        DemasiadasSolicitudesException ex = assertThrows(DemasiadasSolicitudesException.class,
                () -> limitador.verificar("1.1.1.4", "mgomez"));
        assertEquals(15 * 60, ex.getSegundosParaReintentar());
        assertDoesNotThrow(() -> limitador.verificar("1.1.1.4", "otro"), "otros usuarios siguen ingresando");
    }

    @Test
    void bloqueaLaIpTrasElMaximoDeFallidosAunqueCambieElUsuario() {
        for (int i = 0; i < 5; i++) limitador.registrarFallido("2.2.2.2", "u" + i);

        assertThrows(DemasiadasSolicitudesException.class, () -> limitador.verificar("2.2.2.2", "nuevo"));
        assertDoesNotThrow(() -> limitador.verificar("2.2.2.3", "nuevo"), "otras IP siguen ingresando");
    }

    @Test
    void unIngresoCorrectoLimpiaElContadorDelUsuario() {
        fallar("3.3.3.3", "mgomez", 2);
        limitador.registrarExitoso("mgomez");
        fallar("3.3.3.3", "mgomez", 2);

        assertDoesNotThrow(() -> limitador.verificar("3.3.3.3", "mgomez"));
    }

    @Test
    void alVencerLaVentanaSePuedeVolverAIntentar() {
        fallar("4.4.4.4", "mgomez", 3);
        assertThrows(DemasiadasSolicitudesException.class, () -> limitador.verificar("4.4.4.4", "mgomez"));

        reloj.adelantar(Duration.ofMinutes(10));
        DemasiadasSolicitudesException ex = assertThrows(DemasiadasSolicitudesException.class,
                () -> limitador.verificar("4.4.4.4", "mgomez"));
        assertEquals(5 * 60, ex.getSegundosParaReintentar());

        reloj.adelantar(Duration.ofMinutes(5));
        assertDoesNotThrow(() -> limitador.verificar("4.4.4.4", "mgomez"));
    }

    @Test
    void laLimpiezaBorraLasVentanasVencidas() {
        limitador.registrarFallido("5.5.5.5", "mgomez");
        assertEquals(2, limitador.cantidadDeClaves());
        reloj.adelantar(Duration.ofMinutes(15));
        limitador.limpiarVencidas();
        assertEquals(0, limitador.cantidadDeClaves());
    }
}
