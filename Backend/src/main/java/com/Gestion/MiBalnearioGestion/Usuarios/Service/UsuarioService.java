package com.Gestion.MiBalnearioGestion.Usuarios.Service;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosResetContraseniaEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.Datos.DatosUsuarioOlvidadoEmail;
import com.Gestion.MiBalnearioGestion.Common.Email.EmailService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DatosInvalidoException;
import com.Gestion.MiBalnearioGestion.Common.Notificaciones.Notificador;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IResetearContraseniaTokenRepository;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.ResetearContraseniaTokenEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Exception.CuentaEncontradaException;
import com.Gestion.MiBalnearioGestion.Usuarios.Exception.CuentaNoEncontradaException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsuarioService implements IUsuarioService {

    private final CredencialRepositorio credencialRepositorio;
    private final IResetearContraseniaTokenRepository resetTokenRepositorio;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final ClientesRepository clientesRepository;
    private final EmpleadosRepositorio empleadosRepositorio;
    private final Notificador notificador;

    /**
     * "Olvidé mi usuario": por cada cuenta activa (cliente o empleado) con ese email, manda el nombre
     * de usuario por mail después del commit. Si no hay ninguna no hace nada ni lanza excepción:
     * el controller responde siempre lo mismo para no revelar qué emails están registrados.
     */
    @Transactional
    @Override
    public void enviarUsuarioOlvidado(String email) {
        String buscado = email == null ? "" : email.trim();
        List<DatosUsuarioOlvidadoEmail> envios = new ArrayList<>();

        clientesRepository.findByEmail(buscado).ifPresent(c ->
                datosSiEstaActiva(c.getUsuario(), c.getEmail(), c.getNombre()).ifPresent(envios::add));
        empleadosRepositorio.findByEmail(buscado).ifPresent(e ->
                datosSiEstaActiva(e.getUsuario(), e.getEmail(), e.getNombre()).ifPresent(envios::add));

        if (envios.isEmpty()) {
            log.debug("Usuario olvidado: sin cuenta activa para el email solicitado");
            return;
        }
        for (DatosUsuarioOlvidadoEmail datos : envios) {
            notificador.despuesDelCommit("usuario olvidado",
                    () -> emailService.enviarUsuarioOlvidado(datos));
        }
    }

    /** Lee usuario → credencial dentro de la transacción; vacío si no hay credencial o está deshabilitada. */
    private Optional<DatosUsuarioOlvidadoEmail> datosSiEstaActiva(UsuarioEntity usuario, String email, String nombre) {
        if (usuario == null || usuario.getCredencial() == null) {
            return Optional.empty();
        }
        CredencialEntity credencial = usuario.getCredencial();
        if (!credencial.isEnabled()) {
            return Optional.empty();
        }
        return Optional.of(new DatosUsuarioOlvidadoEmail(email, nombre, credencial.getNombreUsuario()));
    }

    @Transactional
    @Override
    public void desactivarCuenta(UsuarioEntity usuario) {
        CredencialEntity credencial = credencialRepositorio.findByUsuario(usuario)
                .orElseThrow(() -> new CuentaNoEncontradaException("No tiene credencial asociada", "CredencialEntity"));
        credencial.setEnabled(false);
        invalidarSesiones(credencial);
        credencialRepositorio.save(credencial);
    }

    @Transactional
    @Override
    public void cerrarSesionesAbiertas(UsuarioEntity usuario) {
        CredencialEntity credencial = credencialRepositorio.findByUsuario(usuario)
                .orElseThrow(() -> new CuentaNoEncontradaException("No tiene credencial asociada", "CredencialEntity"));
        marcarCorteDeSesiones(credencial);
        credencialRepositorio.save(credencial);
    }

    /** Sin refresh token no puede renovar la sesión, y los access tokens vigentes dejan de valer al instante. */
    private static void invalidarSesiones(CredencialEntity credencial) {
        credencial.setRefreshToken(null);
        marcarCorteDeSesiones(credencial);
    }

    /** El iat del JWT tiene precisión de segundos: la marca también, para que un token emitido justo después valga. */
    private static void marcarCorteDeSesiones(CredencialEntity credencial) {
        credencial.setSesionesValidasDesde(Instant.now().truncatedTo(ChronoUnit.SECONDS));
    }

    @Transactional
    @Override
    public void reactivarCuenta(UsuarioEntity usuario) {
        CredencialEntity credencial = credencialRepositorio.findByUsuario(usuario)
                .orElseThrow(() -> new CuentaNoEncontradaException("No tiene credencial asociada", "CredencialEntity"));
        if (credencial.isEnabled()) {
            throw new DatosInvalidoException("La cuenta ya está activa", "CredencialEntity");
        }
        credencial.setEnabled(true);
        credencialRepositorio.save(credencial);
    }

    @Transactional
    @Override
    public void cambiarNombreUsuario(UsuarioEntity usuario, String nuevoNombre) {
        if (credencialRepositorio.findByNombreUsuario(nuevoNombre).isPresent()) {
            throw new CuentaEncontradaException("Ya existe ese nombre de usuario", "CredencialEntity");
        }

        CredencialEntity credencial = credencialRepositorio
                .findByUsuario(usuario)
                .orElseThrow(() -> new CuentaNoEncontradaException("No tiene credencial asociada", "CredencialEntity"));
        credencial.setNombreUsuario(nuevoNombre);
        credencialRepositorio.save(credencial);
    }

    @Transactional
    @Override
    public void cambiarContrasenia(UsuarioEntity usuario,
                                   String contraseniaActual,
                                   String nuevaContrasenia,
                                   PasswordEncoder passwordEncoder) {
        CredencialEntity credencial = credencialRepositorio
                .findByUsuario(usuario).orElseThrow(() -> new CuentaNoEncontradaException("No tiene credencial asociada", "CredencialEntity"));

        if (!passwordEncoder.matches(contraseniaActual, credencial.getContrasenia())) {
            throw new DatosInvalidoException("La contraseña actual es incorrecta", "CredentialEntity");
        }
        credencial.setContrasenia(passwordEncoder.encode(nuevaContrasenia));
        invalidarSesiones(credencial); // también la sesión desde la que se hizo el cambio
        credencialRepositorio.save(credencial);
    }

    @Transactional
    @Override
    public void solicitarResetContrasenia(String nombreUsuario) {
        // Sin excepciones si no hay cuenta: el controller responde siempre lo mismo para no revelar
        // qué usuarios existen. Las cuentas deshabilitadas tampoco reciben el mail.
        Optional<CredencialEntity> encontrada = credencialRepositorio.findByNombreUsuario(nombreUsuario);
        if (encontrada.isEmpty() || !encontrada.get().isEnabled()) {
            log.debug("Reset de contraseña: sin cuenta activa para el usuario solicitado");
            return;
        }
        CredencialEntity credencial = encontrada.get();
        Optional<String> emailEncontrado = resolverEmail(credencial);
        if (emailEncontrado.isEmpty()) {
            log.warn("Reset de contraseña: la credencial {} no tiene email asociado", credencial.getId());
            return;
        }
        String email = emailEncontrado.get();
        resetTokenRepositorio.deleteByCredencial(credencial);
        // credencial_id es único: el DELETE tiene que llegar a la base antes del INSERT del token nuevo.
        // Sin el flush, Hibernate ejecuta el INSERT (id IDENTITY) primero y falla con "Duplicate entry".
        resetTokenRepositorio.flush();
        String token = UUID.randomUUID().toString();
        resetTokenRepositorio.save(ResetearContraseniaTokenEntity.builder()
                .token(token)
                .credencial(credencial)
                .expiracion(LocalDateTime.now().plusMinutes(30))
                .usado(false)
                .build());

        DatosResetContraseniaEmail datos =
                new DatosResetContraseniaEmail(email, credencial.getNombreUsuario(), token);
        notificador.despuesDelCommit("reset de contraseña",
                () -> emailService.enviarResetContrasenia(datos.email(), datos.nombreUsuario(), datos.token()));
    }

    @Transactional
    @Override
    public void resetearContrasenia(String token, String nuevaContrasenia) {
        ResetearContraseniaTokenEntity resetToken = resetTokenRepositorio
                .findByToken(token)
                .orElseThrow(() -> new DatosInvalidoException("El enlace de recuperación no es valido", "CredencialEntity"));

        if (resetToken.isUsado()) {
            throw new DatosInvalidoException("Este enlace ya fue utilizado. Solicita uno nuevo","credencialEntity");
        }
        if (LocalDateTime.now().isAfter(resetToken.getExpiracion())) {
            resetTokenRepositorio.delete(resetToken);
            throw new DatosInvalidoException("El enlace expiró. Solicite uno nuevo", "CredentialEntity");
        }
        CredencialEntity credencial = resetToken.getCredencial();
        credencial.setContrasenia(passwordEncoder.encode(nuevaContrasenia));
        invalidarSesiones(credencial);
        credencialRepositorio.save(credencial);
        resetToken.setUsado(true);
        resetTokenRepositorio.save(resetToken);
    }

    private Optional<String> resolverEmail(CredencialEntity credencial) {
        UsuarioEntity usuario = credencial.getUsuario();
        if (usuario == null) {
            return Optional.empty();
        }
        if (usuario.getCliente() != null) {
            return Optional.ofNullable(usuario.getCliente().getEmail());
        }
        if (usuario.getEmpleado() != null) {
            return Optional.ofNullable(usuario.getEmpleado().getEmail());
        }
        return Optional.empty();
    }
}


