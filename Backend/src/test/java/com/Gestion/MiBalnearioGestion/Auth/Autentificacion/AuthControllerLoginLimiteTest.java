package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthRequest;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthResponse;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.IAuthService;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.CuentaDadaDeBajaException;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorLogin;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** POST /auth/login con el límite de intentos fallidos real (5 por usuario y 20 por IP cada 15 minutos). */
class AuthControllerLoginLimiteTest {

    private static final AuthRequest LOGIN = new AuthRequest("mgomez", "Segura2026!");

    private IAuthService authService;
    private AuthController controller;

    @BeforeEach
    void preparar() {
        authService = mock(IAuthService.class);
        controller = new AuthController(authService, mock(IUsuarioService.class),
                new LimitadorSolicitudes(5, 15, 3, 60), new LimitadorLogin(5, 20, 15));
    }

    @Test
    void conCincoFallidosElSextoIntentoEs429SinLlegarAAutenticar() {
        when(authService.authenticate(any())).thenThrow(new BadCredentialsException("mal"));
        for (int i = 0; i < 5; i++) {
            assertThrows(BadCredentialsException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.0.1")));
        }

        assertThrows(DemasiadasSolicitudesException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.0.2")));
        verify(authService, times(5)).authenticate(any());
    }

    @Test
    void bloqueadoTambienConLaContraseniaCorrecta() {
        when(authService.authenticate(any())).thenThrow(new BadCredentialsException("mal"));
        for (int i = 0; i < 5; i++) {
            assertThrows(BadCredentialsException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.0.1")));
        }
        reset(authService);
        when(authService.authenticate(any())).thenReturn(new AuthResponse("a", "r"));

        assertThrows(DemasiadasSolicitudesException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.0.1")));
        verifyNoInteractions(authService);
    }

    @Test
    void elIngresoCorrectoLimpiaLosFallidosDelUsuario() {
        when(authService.authenticate(any()))
                .thenThrow(new BadCredentialsException("mal"), new BadCredentialsException("mal"),
                        new BadCredentialsException("mal"), new BadCredentialsException("mal"))
                .thenReturn(new AuthResponse("a", "r"))
                .thenThrow(new BadCredentialsException("mal"));
        for (int i = 0; i < 4; i++) {
            assertThrows(BadCredentialsException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.1.1")));
        }
        assertEquals(HttpStatus.OK, controller.authenticateUser(LOGIN, desde("10.0.1.1")).getStatusCode());

        // Vuelve a empezar de cero: un fallido más no bloquea
        assertThrows(BadCredentialsException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.1.1")));
        assertThrows(BadCredentialsException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.1.1")));
    }

    @Test
    void laCuentaDadaDeBajaNoCuentaComoFallido() {
        when(authService.authenticate(any())).thenThrow(new CuentaDadaDeBajaException());
        for (int i = 0; i < 10; i++) {
            assertThrows(CuentaDadaDeBajaException.class, () -> controller.authenticateUser(LOGIN, desde("10.0.2.1")));
        }
        verify(authService, times(10)).authenticate(any());
    }

    @Test
    void elPersonalDetrasDeLaMismaIpNoSeBloqueaPorIngresarBien() {
        when(authService.authenticate(any())).thenReturn(new AuthResponse("a", "r"));
        for (int i = 0; i < 40; i++) {
            AuthRequest login = new AuthRequest("empleado" + i, "Segura2026!");
            assertEquals(HttpStatus.OK, controller.authenticateUser(login, desde("200.1.1.1")).getStatusCode());
        }
    }

    private static MockHttpServletRequest desde(String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr(ip);
        return request;
    }
}
