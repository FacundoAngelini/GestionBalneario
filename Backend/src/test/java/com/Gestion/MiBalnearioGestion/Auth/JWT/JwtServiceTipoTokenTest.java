package com.Gestion.MiBalnearioGestion.Auth.JWT;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.IdentidadCuenta;
import com.Gestion.MiBalnearioGestion.Clientes.Entity.ClienteEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EEstadoEmpleado;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EmpleadoEntity;
import com.Gestion.MiBalnearioGestion.Usuarios.Entity.UsuarioEntity;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Cada token dice para qué sirve, y lleva el mismo ID público que la base da para esa cuenta. Tokens reales, sin base. */
class JwtServiceTipoTokenTest {

    private static final String SECRETO = "secreto-solo-para-tests-9f3c1a7e5b2d8046-abcdef";

    private final JwtService servicio = conSecreto(SECRETO);

    @Test
    void elTokenDeAccesoNoSirveComoRefresh() {
        String token = servicio.generateToken(credencial(new UsuarioEntity()));

        assertTrue(servicio.esTokenDeAcceso(token));
        assertFalse(servicio.esRefreshToken(token));
    }

    @Test
    void elRefreshNoSirveComoTokenDeAcceso() {
        String token = servicio.generateRefreshToken(credencial(new UsuarioEntity()));

        assertTrue(servicio.esRefreshToken(token));
        assertFalse(servicio.esTokenDeAcceso(token));
    }

    @Test
    void unTokenSinTipoNoSirveParaNinguno() {
        String anterior = Jwts.builder().subject("mgomez")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8))).compact();

        assertFalse(servicio.esTokenDeAcceso(anterior));
        assertFalse(servicio.esRefreshToken(anterior));
    }

    @Test
    void conOtraFirmaNoSeLeeElTipo() {
        String ajeno = conSecreto("otro-secreto-solo-para-tests-1234567890-abcdef")
                .generateToken(credencial(new UsuarioEntity()));

        assertThrows(JwtException.class, () -> servicio.esTokenDeAcceso(ajeno));
    }

    @Test
    void elIdPublicoDelTokenEsElDeLaIdentidadDeLaCuenta() {
        UUID id = UUID.randomUUID();
        UsuarioEntity cliente = new UsuarioEntity();
        cliente.setCliente(ClienteEntity.builder().publicId(id).build());
        UsuarioEntity empleado = new UsuarioEntity();
        empleado.setEmpleado(EmpleadoEntity.builder().publicId(id).estadoEmpleado(EEstadoEmpleado.ACTIVO).build());

        assertEquals(new IdentidadCuenta(id, null).publicId(),
                servicio.extractPublicId(servicio.generateToken(credencial(cliente))));
        assertEquals(new IdentidadCuenta(null, id).publicId(),
                servicio.extractPublicId(servicio.generateToken(credencial(empleado))));
        assertNull(servicio.extractPublicId(servicio.generateToken(credencial(new UsuarioEntity()))));
        assertNull(new IdentidadCuenta(null, null).publicId());
    }

    private static CredencialEntity credencial(UsuarioEntity usuario) {
        return CredencialEntity.builder().nombreUsuario("mgomez").enabled(true).usuario(usuario).build();
    }

    private static JwtService conSecreto(String secreto) {
        JwtService jwt = new JwtService();
        ReflectionTestUtils.setField(jwt, "jwtSecretKey", secreto);
        ReflectionTestUtils.setField(jwt, "jwtExpiration", 900_000L);
        ReflectionTestUtils.setField(jwt, "refreshTokenExpiration", 604_800_000L);
        return jwt;
    }
}
