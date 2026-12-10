package com.Gestion.MiBalnearioGestion.Common.Seguridad;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de solicitudes de los endpoints públicos de recuperación de cuenta
 * ("olvidé mi usuario" y "olvidé mi contraseña") y de la solicitud de reactivación,
 * en memoria y con ventanas fijas. La reactivación lleva sus propios contadores (mismos valores):
 * recibe usuario y contraseña, así que el límite también frena a quien quiera probar contraseñas.
 *
 * - Por IP: suma los dos endpoints (por defecto 5 cada 15 minutos).
 * - Por destino (email o nombre de usuario, en minúsculas): por defecto 3 por hora.
 *
 * Se verifica ANTES de buscar la cuenta, así que el 429 sale igual exista o no: no revela nada.
 * Limitaciones: se reinicia con el backend y no se comparte entre varias instancias.
 */
@Component
@Slf4j
public class LimitadorSolicitudes {

    private record Ventana(Instant inicio, Duration duracion, int cantidad) {
        boolean vencida(Instant ahora) {
            return !ahora.isBefore(inicio.plus(duracion));
        }
    }

    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();
    private final Clock reloj;
    private final int maximoPorIp;
    private final Duration ventanaPorIp;
    private final int maximoPorDestino;
    private final Duration ventanaPorDestino;

    @Autowired
    public LimitadorSolicitudes(
            @Value("${app.limite-recuperacion.maximo-por-ip:5}") int maximoPorIp,
            @Value("${app.limite-recuperacion.minutos-por-ip:15}") long minutosPorIp,
            @Value("${app.limite-recuperacion.maximo-por-destino:3}") int maximoPorDestino,
            @Value("${app.limite-recuperacion.minutos-por-destino:60}") long minutosPorDestino) {
        this(Clock.systemUTC(), maximoPorIp, minutosPorIp, maximoPorDestino, minutosPorDestino);
    }

    /** Para tests: permite un reloj falso. */
    LimitadorSolicitudes(Clock reloj, int maximoPorIp, long minutosPorIp,
                         int maximoPorDestino, long minutosPorDestino) {
        this.reloj = reloj;
        this.maximoPorIp = maximoPorIp;
        this.ventanaPorIp = Duration.ofMinutes(minutosPorIp);
        this.maximoPorDestino = maximoPorDestino;
        this.ventanaPorDestino = Duration.ofMinutes(minutosPorDestino);
    }

    /** Cuenta una solicitud de recuperación; lanza {@link DemasiadasSolicitudesException} si se pasa. */
    public void verificarRecuperacion(String ip, String destino) {
        verificarPar("", ip, destino);
    }

    /** Cuenta una solicitud de reactivación (por IP y por nombre de usuario), con contadores propios. */
    public void verificarReactivacion(String ip, String nombreUsuario) {
        verificarPar("reactivacion-", ip, nombreUsuario);
    }

    private void verificarPar(String prefijo, String ip, String destino) {
        verificar(prefijo + "ip:" + ip, maximoPorIp, ventanaPorIp);
        String normalizado = destino == null ? "" : destino.trim().toLowerCase(Locale.ROOT);
        verificar(prefijo + "destino:" + normalizado, maximoPorDestino, ventanaPorDestino);
    }

    private void verificar(String clave, int maximo, Duration duracion) {
        Instant ahora = reloj.instant();
        Ventana ventana = ventanas.compute(clave, (k, actual) ->
                actual == null || actual.vencida(ahora)
                        ? new Ventana(ahora, duracion, 1)
                        : new Ventana(actual.inicio(), actual.duracion(), actual.cantidad() + 1));
        if (ventana.cantidad() > maximo) {
            long segundos = Math.max(1, Duration.between(ahora, ventana.inicio().plus(duracion)).toSeconds());
            log.warn("Límite de solicitudes superado ({})", clave.contains("destino:") ? "destino" : clave);
            throw new DemasiadasSolicitudesException(segundos);
        }
    }

    /** Borra las ventanas vencidas para que el mapa no crezca sin límite. */
    @Scheduled(fixedDelay = 600_000)
    public void limpiarVencidas() {
        Instant ahora = reloj.instant();
        ventanas.entrySet().removeIf(e -> e.getValue().vencida(ahora));
    }

    int cantidadDeClaves() {
        return ventanas.size();
    }
}
