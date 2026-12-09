package com.Gestion.MiBalnearioGestion.Reservas.Servicio;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.AccionInvalidaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.ConfiguracionTemporadaEntity;
import com.Gestion.MiBalnearioGestion.Reservas.Entity.EReservaEstado;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ConfgTemporadaRepository;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ReservaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TemporadaServicio implements ITemporadaServicio {

    /** Reservas que siguen vigentes: no pueden quedar fuera de la temporada. */
    private static final List<EReservaEstado> ESTADOS_ACTIVOS = List.of(EReservaEstado.PENDIENTE, EReservaEstado.CONFIRMADA);

    private final ConfgTemporadaRepository configRepository;
    private final ReservaRepository reservaRepository;

    /**
     * Crea una nueva configuración. La vigente es siempre la última, así que se conserva el historial.
     * Si alguna reserva pendiente o confirmada quedaría fuera de las nuevas fechas, no se guarda (422):
     * hay que resolver esas reservas antes. Las reservas existentes no se modifican (las de modalidad
     * TEMPORADA conservan el fin que tenían al crearse) y las tarifas tampoco.
     */
    @Transactional
    public ConfiguracionTemporadaEntity guardar(LocalDate inicio, LocalDate fin) {
        if (fin.isBefore(inicio)) {
            throw new DatosInvalidoException("El fin de temporada no puede ser anterior al inicio", "ConfiguracionTemporadaEntity");
        }
        long fuera = reservaRepository.contarFueraDeRango(inicio, fin, ESTADOS_ACTIVOS);
        if (fuera > 0) {
            throw new AccionInvalidaException(
                    (fuera == 1 ? "1 reserva pendiente o confirmada quedaría" : fuera + " reservas pendientes o confirmadas quedarían")
                            + " fuera de la temporada. Resolvelas antes de cambiar las fechas.",
                    "ConfiguracionTemporadaEntity");
        }

        String anterior = configRepository.findFirstByOrderByIdDesc()
                .map(c -> c.getInicioTemporada() + " al " + c.getFin_temporada())
                .orElse("sin temporada");
        ConfiguracionTemporadaEntity guardada = configRepository.save(ConfiguracionTemporadaEntity.builder()
                .inicioTemporada(inicio)
                .fin_temporada(fin)
                .build());

        // Solo el admin cambia la temporada (PUT /temporada): queda registrado quién y de qué fechas a cuáles
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String usuario = auth == null ? "sistema" : auth.getName();
        log.info("Temporada cambiada por {}: {} -> {} al {}", usuario, anterior, inicio, fin);
        return guardada;
    }
}
