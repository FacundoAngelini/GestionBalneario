package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthRequest;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.DTO.AuthResponse;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.Service.IAuthService;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.*;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorLogin;
import com.Gestion.MiBalnearioGestion.Common.Seguridad.LimitadorSolicitudes;
import com.Gestion.MiBalnearioGestion.Usuarios.DTO.UsuarioDTO;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.IUsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth Controller", description = "Endpoints públicos y de seguridad para el control de acceso, registro de usuarios, renovación de sesiones JWT y recuperación de cuentas")
public class AuthController {

    private final IAuthService authService;
    private final IUsuarioService usuarioService;
    private final LimitadorSolicitudes limitador;
    private final LimitadorLogin limitadorLogin;

    @PostMapping("/login")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Inicio de sesión de usuarios", description = "Autentica las credenciales del usuario (username/password) y retorna un par de tokens criptográficos (Access Token y Refresh Token) si el acceso es válido.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Autenticación exitosa. Se retornan los tokens JWT"),
            @ApiResponse( responseCode = "400", description = "Formato de payload inválido", content = @Content),
            @ApiResponse(responseCode = "401", description = "Credenciales de acceso incorrectas o usuario inexistente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Cliente dado de baja con la contraseña correcta (código CUENTA_DADA_DE_BAJA)", content = @Content),
            @ApiResponse(responseCode = "429", description = "Demasiados intentos fallidos para el usuario o desde la IP", content = @Content)
    })
    public ResponseEntity<AuthResponse> authenticateUser(@Valid @RequestBody AuthRequest authRequest, HttpServletRequest http) {
        String ip = http.getRemoteAddr();
        limitadorLogin.verificar(ip, authRequest.nombreUsuario());
        try {
            AuthResponse respuesta = authService.authenticate(authRequest);
            limitadorLogin.registrarExitoso(authRequest.nombreUsuario());
            return ResponseEntity.ok(respuesta);
        } catch (BadCredentialsException e) {
            // Solo las credenciales incorrectas cuentan; el 403 de cuenta de baja ya tenía la contraseña bien
            limitadorLogin.registrarFallido(ip, authRequest.nombreUsuario());
            throw e;
        }
    }

    @PostMapping("/refresh")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Renovación de Access Token mediante Refresh Token", description = "Permite a las aplicaciones cliente extender la sesión activa obteniendo un nuevo Access Token de corta duración sin interrumpir la experiencia del usuario.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Token renovado con éxito"),
            @ApiResponse(responseCode = "400", description = "Token vacío, que no es un Refresh Token o que no coincide con el vigente de la cuenta", content = @Content),
            @ApiResponse(responseCode = "401", description = "Token corrupto o vencido, o cuenta deshabilitada. Hay que volver a iniciar sesión", content = @Content),
            @ApiResponse(responseCode = "404", description = "La cuenta del token no existe", content = @Content)
    })
    public ResponseEntity<AuthResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        AuthResponse response = authService.refreshAccessToken(request.refreshToken());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/register")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Autoregistro público de nuevos clientes", description = "Permite el alta directa y autónoma de usuarios en el sistema. Crea de forma simultánea la entidad de cliente y sus credenciales de seguridad iniciales.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Usuario registrado con éxito en la plataforma"),
            @ApiResponse(responseCode = "400", description = "Errores de validación en los datos de entrada (Contraseña débil, email inválido, etc.)", content = @Content),
            @ApiResponse(responseCode = "409", description = "Conflicto - El nombre de usuario, DNI, email o teléfono ya se encuentra registrado", content = @Content)
    })
    public ResponseEntity<UsuarioDTO> registerUser(@Valid @RequestBody NewAccountRequest newAccountRequest) {
        UsuarioDTO usuarioCreado = authService.register(newAccountRequest);
        return new ResponseEntity<>(usuarioCreado, HttpStatus.CREATED);
    }

    @PostMapping("/contrasenia-olvidada")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Solicitar restablecimiento de contraseña", description = "Gatilla el proceso de recuperación por olvido. Si el identificador coincide con un usuario activo, se despacha un correo electrónico con un token de verificación seguro de un solo uso.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud procesada (Por motivos de seguridad y enumeración de usuarios, la respuesta siempre es genérica)"),
            @ApiResponse(responseCode = "400", description = "Nombre de usuario vacío", content = @Content),
            @ApiResponse(responseCode = "429", description = "Demasiadas solicitudes desde la misma IP o para el mismo usuario", content = @Content)
    })
    public ResponseEntity<ContraseniaResponseDTO> solicitarReset(
            @Valid @RequestBody ContraseniaOlvidadaDTO request, HttpServletRequest http) {
        limitador.verificarRecuperacion(http.getRemoteAddr(), request.nombreUsuario());
        try {
            usuarioService.solicitarResetContrasenia(request.nombreUsuario());
        } catch (RuntimeException e) {
            // Un error (p. ej. de base) solo puede ocurrir si la cuenta existe: responder lo mismo
            // para no revelarla. Se captura acá, fuera de la transacción, para cubrir también el rollback.
            log.error("Reset de contraseña: error al procesar la solicitud", e);
        }
        return ResponseEntity.ok(ContraseniaResponseDTO.builder()
                .mensaje(MENSAJE_CONTRASENIA_OLVIDADA)
                .build());
    }

    static final String MENSAJE_CONTRASENIA_OLVIDADA =
            "Si el usuario existe, recibirás un email con las instrucciones.";

    static final String MENSAJE_USUARIO_OLVIDADO =
            "Si el email está registrado, recibirás un correo con tu nombre de usuario.";

    @PostMapping("/usuario-olvidado")
    @PreAuthorize("permitAll()")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Recordar el nombre de usuario", description = "Si el email pertenece a una cuenta activa (cliente o empleado), se envía por correo el nombre de usuario. La respuesta es siempre la misma, exista o no el email, para no revelar qué cuentas están registradas.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud procesada (respuesta genérica, exista o no el email)"),
            @ApiResponse(responseCode = "400", description = "Email vacío o con formato inválido", content = @Content),
            @ApiResponse(responseCode = "429", description = "Demasiadas solicitudes desde la misma IP o para el mismo email", content = @Content)
    })
    public ResponseEntity<ContraseniaResponseDTO> usuarioOlvidado(
            @Valid @RequestBody UsuarioOlvidadoDTO request, HttpServletRequest http) {
        limitador.verificarRecuperacion(http.getRemoteAddr(), request.email());
        usuarioService.enviarUsuarioOlvidado(request.email());
        return ResponseEntity.ok(ContraseniaResponseDTO.builder()
                .mensaje(MENSAJE_USUARIO_OLVIDADO)
                .build());
    }

    @PostMapping("/resetear-contrasenia")
    @SecurityRequirements // público: sin candado
    @Operation(summary = "Confirmar y aplicar nueva contraseña", description = "Paso final del flujo de recuperación. Valida la vigencia del token recibido por correo e impacta la nueva contraseña en la base de datos tras verificar su nivel de complejidad.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contraseña actualizada e impactada con éxito"),
            @ApiResponse(responseCode = "400", description = "Token inválido, expirado o la nueva contraseña no cumple con los requisitos de seguridad", content = @Content)
    })
    public ResponseEntity<ContraseniaResponseDTO> resetearContrasenia(
            @Valid @RequestBody ResetearContraseniaDTO request) {
        usuarioService.resetearContrasenia(request.token(), request.nuevaContrasenia());
        return ResponseEntity.ok(ContraseniaResponseDTO.builder()
                .mensaje("Contraseña actualizada correctamente.")
                .build());
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Cierre de sesión e invalidación de token", description = "Recibe el token Bearer activo en las cabeceras HTTP y lo envía a la lista negra del servidor (Blacklist) para revocar su capacidad de acceso de forma inmediata.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Sesión cerrada con éxito. Token invalidado (Sin contenido)", content = @Content),
            @ApiResponse(responseCode = "401", description = "Cabecera Authorization ausente o mal formateada", content = @Content)
    })
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) // la manda el candado (BearerAuth)
            @RequestHeader("Authorization") String authHeader) {
        authService.logout(authHeader);
        return ResponseEntity.noContent().build();
    }
}