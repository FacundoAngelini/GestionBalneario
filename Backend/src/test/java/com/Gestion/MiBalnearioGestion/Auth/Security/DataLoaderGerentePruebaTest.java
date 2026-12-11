package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Entity.CredencialEntity;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio.CredencialRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.Permisos.Repositorio.PermisosRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Repositorio.RolesRepositorio;
import com.Gestion.MiBalnearioGestion.Auth.Roles.Roles;
import com.Gestion.MiBalnearioGestion.Auth.Roles.RolesEntity;
import com.Gestion.MiBalnearioGestion.Clientes.Repository.ClientesRepository;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.EtipoRol;
import com.Gestion.MiBalnearioGestion.Empleados.Entities.RolEntity;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.EmpleadosRepositorio;
import com.Gestion.MiBalnearioGestion.Empleados.Repositorio.RolRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.MesaRepositorio;
import com.Gestion.MiBalnearioGestion.Recursos.Repositorios.RecursoRepositorio;
import com.Gestion.MiBalnearioGestion.Reservas.Repositorios.ConfgTemporadaRepository;
import com.Gestion.MiBalnearioGestion.Sector.Repositorio.SectorRepositorio;
import com.Gestion.MiBalnearioGestion.Usuarios.Repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Base nueva: admin_supremo se crea siempre; gerente_prueba, solo con SEED_GERENTE_PASSWORD. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DataLoaderGerentePruebaTest {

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

    @BeforeEach
    void baseNueva() {
        for (Roles rol : Roles.values()) {
            when(roles.findByRole(rol)).thenReturn(Optional.of(new RolesEntity(rol)));
        }
        for (EtipoRol tipo : EtipoRol.values()) {
            when(rolesDeNegocio.findByTipoRol(tipo)).thenReturn(Optional.of(RolEntity.builder().tipoRol(tipo).build()));
        }
        ReflectionTestUtils.setField(dataLoader, "seedAdminPassword", "admin-de-test");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void sinContraseniaDefinidaNoCreaElGerente(String valor) throws Exception {
        ReflectionTestUtils.setField(dataLoader, "seedGerentePassword", valor);

        dataLoader.run();

        assertEquals(List.of("admin_supremo"), cuentasCreadas());
        verify(empleados, never()).save(any());
    }

    @Test
    void conContraseniaDefinidaCreaElGerente() throws Exception {
        ReflectionTestUtils.setField(dataLoader, "seedGerentePassword", "gerente-de-test");

        dataLoader.run();

        assertEquals(List.of("admin_supremo", "gerente_prueba"), cuentasCreadas());
        verify(passwordEncoder).encode("gerente-de-test");
        verify(empleados).save(any());
    }

    @Test
    void siElGerenteYaExisteNoLoVuelveACrear() throws Exception {
        ReflectionTestUtils.setField(dataLoader, "seedGerentePassword", "gerente-de-test");
        when(credenciales.existsByNombreUsuario("gerente_prueba")).thenReturn(true);

        dataLoader.run();

        assertEquals(List.of("admin_supremo"), cuentasCreadas());
        verify(empleados, never()).save(any());
    }

    private List<String> cuentasCreadas() {
        ArgumentCaptor<CredencialEntity> captor = ArgumentCaptor.forClass(CredencialEntity.class);
        verify(credenciales, atLeastOnce()).save(captor.capture());
        return captor.getAllValues().stream().map(CredencialEntity::getNombreUsuario).toList();
    }
}
