package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Login (G.2): la contraseña se compara antes de mirar si la cuenta está deshabilitada.
 * Sin esto, "cuenta deshabilitada" le confirmaba a cualquiera que la cuenta existe.
 */
class ProveedorDeCredencialesTest {

    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String CLAVE = "Segura2026!";

    private final Map<String, CredencialEntity> cuentas = Map.of(
            "activa", credencial("activa", true),
            "debaja", credencial("debaja", false));

    private final UserDetailsService usuarios = nombre -> Optional.ofNullable(cuentas.get(nombre))
            .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));

    private final DaoAuthenticationProvider proveedor = SecurityConfig.proveedorDeCredenciales(usuarios, ENCODER);

    @Test
    void cuentaActivaConContraseniaCorrectaIngresa() {
        Authentication resultado = proveedor.authenticate(token("activa", CLAVE));
        assertTrue(resultado.isAuthenticated());
    }

    @Test
    void cuentaDeshabilitadaConContraseniaIncorrectaNoSeDistingueDeUnaClaveMal() {
        assertThrows(BadCredentialsException.class, () -> proveedor.authenticate(token("debaja", "otra")));
    }

    @Test
    void usuarioInexistenteDaElMismoErrorQueUnaClaveMal() {
        assertThrows(BadCredentialsException.class, () -> proveedor.authenticate(token("nadie", CLAVE)));
    }

    @Test
    void cuentaDeshabilitadaConContraseniaCorrectaRecienAhiInformaLaBaja() {
        assertThrows(DisabledException.class, () -> proveedor.authenticate(token("debaja", CLAVE)));
    }

    private static UsernamePasswordAuthenticationToken token(String usuario, String clave) {
        return new UsernamePasswordAuthenticationToken(usuario, clave);
    }

    private static CredencialEntity credencial(String nombre, boolean habilitada) {
        return CredencialEntity.builder().nombreUsuario(nombre).contrasenia(ENCODER.encode(CLAVE)).enabled(habilitada).build();
    }
}
