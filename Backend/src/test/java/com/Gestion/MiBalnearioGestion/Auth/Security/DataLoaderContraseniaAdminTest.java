package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.Permisos.Repositorio.PermisosRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Repositorio.RolesRepositorio;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.RolRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.MesaRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ConfgTemporadaRepository;
import com.Gestion.MiBalnearioGestion.Sector.Repositorio.SectorRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;

/** Sin SEED_ADMIN_PASSWORD el backend no arranca: nunca se crea admin_supremo con contraseña vacía. */
@ExtendWith(MockitoExtension.class)
class DataLoaderContraseniaAdminTest {

    @Mock private PermisosRepositorio permisos;
    @Mock private RolesRepositorio roles;
    @Mock private CredencialRepositorio credenciales;
    @Mock private UsuarioRepository usuarios;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private RolRepositorio rolesDeNegocio;
    @Mock private SectorRepositorio sectores;
    @Mock private ClientesRepository clientes;
    @Mock private RecursoRepositorio recursos;
    @Mock private ConfgTemporadaRepository temporada;
    @Mock private EmpleadosRepositorio empleados;
    @Mock private MesaRepositorio mesas;

    @InjectMocks private DataLoader dataLoader;

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void sinContraseniaDeAdminNoArranca(String valor) {
        ReflectionTestUtils.setField(dataLoader, "seedAdminPassword", valor);
        ReflectionTestUtils.setField(dataLoader, "seedGerentePassword", "gerente-de-test");

        IllegalStateException error =
                assertThrows(IllegalStateException.class, () -> dataLoader.validarContraseniaAdmin());

        assertTrue(error.getMessage().contains("SEED_ADMIN_PASSWORD"));
        assertFalse(error.getMessage().contains("gerente-de-test"));
        verifyNoInteractions(credenciales, usuarios, passwordEncoder);
    }

    @Test
    void conContraseniaDeAdminArranca() {
        ReflectionTestUtils.setField(dataLoader, "seedAdminPassword", "admin-de-test");

        assertDoesNotThrow(() -> dataLoader.validarContraseniaAdmin());
    }
}
