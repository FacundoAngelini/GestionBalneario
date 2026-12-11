package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.IAuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.ContraseniaOlvidadaDTO;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.ContraseniaResponseDTO;
import com.Gestion.MiBalnearioGestion.Common.Exepciones.DemasiadasSolicitudesException;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorLogin;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.UnexpectedRollbackException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * POST /auth/contrasenia-olvidada: la respuesta es idéntica exista o no la cuenta,
 * también cuando procesar una cuenta existente falla (error de base o rollback).
 * Sin Spring ni base de datos; límite real con los valores por defecto.
 */
class AuthControllerContraseniaOlvidadaTest {

    private IUsuarioService usuarioService;
    private AuthController controller;

    @BeforeEach
    void preparar() {
        usuarioService = mock(IUsuarioService.class);
        controller = new AuthController(mock(IAuthService.class), usuarioService,
                new LimitadorSolicitudes(5, 15, 3, 60), new LimitadorLogin(5, 20, 15));
    }

    @Test
    void laRespuestaEsIdenticaExistaONoElUsuario() {
        // El servicio no informa si encontró la cuenta: los dos casos terminan sin excepción.
        ResponseEntity<ContraseniaResponseDTO> existente =
                controller.solicitarReset(new ContraseniaOlvidadaDTO("mgomez"), desde("10.0.0.1"));
        ResponseEntity<ContraseniaResponseDTO> inexistente =
                controller.solicitarReset(new ContraseniaOlvidadaDTO("nadie"), desde("10.0.0.1"));

        assertEquals(HttpStatus.OK, existente.getStatusCode());
        assertEquals(existente.getStatusCode(), inexistente.getStatusCode());
        assertEquals(existente.getBody(), inexistente.getBody());
        assertEquals(AuthController.MENSAJE_CONTRASENIA_OLVIDADA, existente.getBody().mensaje());
    }

    @Test
    void unErrorAlProcesarUnaCuentaExistenteDaLaMismaRespuesta() {
        doThrow(new DataAccessResourceFailureException("base caída"))
                .when(usuarioService).solicitarResetContrasenia("mgomez");

        ResponseEntity<ContraseniaResponseDTO> conError =
                controller.solicitarReset(new ContraseniaOlvidadaDTO("mgomez"), desde("10.0.0.2"));
        ResponseEntity<ContraseniaResponseDTO> inexistente =
                controller.solicitarReset(new ContraseniaOlvidadaDTO("nadie"), desde("10.0.0.2"));

        assertEquals(HttpStatus.OK, conError.getStatusCode());
        assertEquals(inexistente.getBody(), conError.getBody());
    }

    @Test
    void unRollbackAlConfirmarLaTransaccionDaLaMismaRespuesta() {
        // Si el repositorio marca la transacción como rollback-only, el error sale al terminar el método.
        doThrow(new UnexpectedRollbackException("rollback"))
                .when(usuarioService).solicitarResetContrasenia("mgomez");

        ResponseEntity<ContraseniaResponseDTO> respuesta =
                controller.solicitarReset(new ContraseniaOlvidadaDTO("mgomez"), desde("10.0.0.3"));

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertEquals(AuthController.MENSAJE_CONTRASENIA_OLVIDADA, respuesta.getBody().mensaje());
    }

    @Test
    void elLimiteSeVerificaAntesDeBuscarLaCuenta() {
        for (int i = 1; i <= 3; i++) {
            int n = i;
            assertDoesNotThrow(() -> controller.solicitarReset(
                    new ContraseniaOlvidadaDTO("mgomez"), desde("10.0.1." + n)));
        }

        assertThrows(DemasiadasSolicitudesException.class, () -> controller.solicitarReset(
                new ContraseniaOlvidadaDTO("MGomez "), desde("10.0.1.4")));
        verify(usuarioService, times(3)).solicitarResetContrasenia(anyString());
    }

    private static MockHttpServletRequest desde(String ip) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(ip);
        return request;
    }
}
