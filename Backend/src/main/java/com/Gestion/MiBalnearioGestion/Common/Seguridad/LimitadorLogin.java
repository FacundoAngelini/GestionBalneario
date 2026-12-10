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
 * Límite de intentos fallidos del login, en memoria y con ventanas fijas.
 *
 * - Solo cuentan los intentos con credenciales incorrectas: el personal suele compartir la IP del
 *   balneario y los ingresos correctos no deben bloquearlo.
 * - Por nombre de usuario (en minúsculas): por defecto 5 fallidos cada 15 minutos. Un ingreso
 *   correcto borra el contador de ese usuario.
 * - Por IP: por defecto 20 fallidos cada 15 minutos.
 *
 * Se verifica ANTES de autenticar: pasado el límite responde 429 aunque la contraseña sea correcta,
 * y como el contador va por el nombre escrito (no por la cuenta), el 429 no revela si la cuenta existe.
 * Limitaciones: se reinicia con el backend y no se comparte entre instancias; quien conozca un
 * usuario puede bloquear su ingreso durante la ventana (costo habitual del límite por usuario).
 */
@Component
@Slf4j
public class LimitadorLogin {

    private record Ventana(Instant inicio, int fallidos) {}

    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();
    private final Clock reloj;
    private final int maximoPorUsuario;
    private final int maximoPorIp;
    private final Duration duracion;

    @Autowired
    public LimitadorLogin(
            @Value("${app.limite-login.maximo-por-usuario:5}") int maximoPorUsuario,
            @Value("${app.limite-login.maximo-por-ip:20}") int maximoPorIp,
            @Value("${app.limite-login.minutos:15}") long minutos) {
        this(Clock.systemUTC(), maximoPorUsuario, maximoPorIp, minutos);
    }

    /** Para tests: permite un reloj falso. */
    LimitadorLogin(Clock reloj, int maximoPorUsuario, int maximoPorIp, long minutos) {
        this.reloj = reloj;
        this.maximoPorUsuario = maximoPorUsuario;
        this.maximoPorIp = maximoPorIp;
        this.duracion = Duration.ofMinutes(minutos);
    }

    /** Lanza {@link DemasiadasSolicitudesException} si el usuario o la IP ya llegaron al máximo de fallidos. */
    public void verificar(String ip, String nombreUsuario) {
        Instant ahora = reloj.instant();
        comprobar(claveUsuario(nombreUsuario), maximoPorUsuario, ahora);
        comprobar(claveIp(ip), maximoPorIp, ahora);
    }

    /** Anota un intento con credenciales incorrectas. */
    public void registrarFallido(String ip, String nombreUsuario) {
        Instant ahora = reloj.instant();
        sumar(claveUsuario(nombreUsuario), ahora);
        sumar(claveIp(ip), ahora);
    }

    /** Ingreso correcto: el usuario vuelve a empezar de cero. La IP no se limpia (puede ser compartida). */
    public void registrarExitoso(String nombreUsuario) {
        ventanas.remove(claveUsuario(nombreUsuario));
    }

    private void comprobar(String clave, int maximo, Instant ahora) {
        Ventana ventana = ventanas.get(clave);
        if (ventana == null || vencida(ventana, ahora) || ventana.fallidos() < maximo) return;
        long segundos = Math.max(1, Duration.between(ahora, ventana.inicio().plus(duracion)).toSeconds());
        log.warn("Límite de intentos de login superado ({})", clave.startsWith("ip:") ? clave : "usuario");
        throw new DemasiadasSolicitudesException(segundos);
    }

    private void sumar(String clave, Instant ahora) {
        ventanas.compute(clave, (k, actual) -> actual == null || vencida(actual, ahora)
                ? new Ventana(ahora, 1)
                : new Ventana(actual.inicio(), actual.fallidos() + 1));
    }

    private boolean vencida(Ventana ventana, Instant ahora) {
        return !ahora.isBefore(ventana.inicio().plus(duracion));
    }

    private static String claveUsuario(String nombreUsuario) {
        return "usuario:" + (nombreUsuario == null ? "" : nombreUsuario.trim().toLowerCase(Locale.ROOT));
    }

    private static String claveIp(String ip) {
        return "ip:" + ip;
    }

    /** Borra las ventanas vencidas para que el mapa no crezca sin límite. */
    @Scheduled(fixedDelay = 600_000)
    public void limpiarVencidas() {
        Instant ahora = reloj.instant();
        ventanas.entrySet().removeIf(e -> vencida(e.getValue(), ahora));
    }

    int cantidadDeClaves() {
        return ventanas.size();
    }
}
