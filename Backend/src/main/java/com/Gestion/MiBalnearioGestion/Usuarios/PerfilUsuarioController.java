package com.Gestion.MiBalnearioGestion.Usuarios;

import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.CambioContraseniaRequest;
import com.Gestion.MiBalnearioGestion.Auth.Credenciales.DTO.CambioNombreUsuarioRequest;
import com.Gestion.MiBalnearioGestion.Usuarios.DTO.PerfilUsuarioResponse;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.CuentaPropiaService;
import com.Gestion.MiBalnearioGestion.Usuarios.Service.PerfilUsuarioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/usuarios")
@RequiredArgsConstructor
@Tag(
        name = "Perfil de usuario",
        description = "Consulta del perfil propio de la cuenta autenticada"
)
public class PerfilUsuarioController {

    private final PerfilUsuarioService perfilUsuarioService;
    private final CuentaPropiaService cuentaPropiaService;

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(
            summary = "Consultar mi perfil",
            description = "Devuelve los datos personales asociados a la cuenta " +
                    "autenticada, sus roles y su tipo de perfil. Cualquier usuario con sesión."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Perfil recuperado correctamente"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Se requiere iniciar sesión",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No se encontró la cuenta asociada",
                    content = @Content
            )
    })
    public ResponseEntity<PerfilUsuarioResponse> obtenerMiPerfil(
            @Parameter(hidden = true) Principal principal
    ) {
        PerfilUsuarioResponse respuesta = perfilUsuarioService.obtenerPerfilActual(principal.getName());
        if (respuesta.empleado() != null) {
            respuesta.empleado().setSueldo(null);
        }
        return ResponseEntity.ok(respuesta);
    }

    @PatchMapping("/me/contrasenia")
    @PreAuthorize("isAuthenticated() and !hasRole('RESTRINGIDO')")
    @Operation(summary = "Cambiar mi contraseña", description = "Para cualquier usuario sobre su propia cuenta. No disponible con acceso restringido. Cierra todas las sesiones de la cuenta: después del cambio hay que volver a iniciar sesión.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Contraseña cambiada; se cierran todas las sesiones", content = @Content),
            @ApiResponse(responseCode = "400", description = "La contraseña nueva no cumple los requisitos o la actual es incorrecta", content = @Content),
            @ApiResponse(responseCode = "403", description = "Cuenta con acceso restringido", content = @Content),
            @ApiResponse(responseCode = "404", description = "No se encontró la cuenta", content = @Content)
    })
    public ResponseEntity<Void> cambiarContrasenia(
            @Parameter(hidden = true) Principal principal, @Valid @RequestBody CambioContraseniaRequest request) {
        cuentaPropiaService.cambiarContrasenia(principal.getName(), request);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/nombre-usuario")
    @PreAuthorize("isAuthenticated() and !hasRole('RESTRINGIDO')")
    @Operation(summary = "Cambiar mi nombre de usuario", description = "Después del cambio hay que volver a iniciar sesión.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Nombre de usuario cambiado", content = @Content),
            @ApiResponse(responseCode = "400", description = "Nombre de usuario inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Cuenta con acceso restringido", content = @Content),
            @ApiResponse(responseCode = "404", description = "No se encontró la cuenta", content = @Content),
            @ApiResponse(responseCode = "409", description = "El nombre de usuario ya está en uso", content = @Content)
    })
    public ResponseEntity<Void> cambiarNombreUsuario(
            @Parameter(hidden = true) Principal principal, @Valid @RequestBody CambioNombreUsuarioRequest request) {
        cuentaPropiaService.cambiarNombreUsuario(principal.getName(), request);
        return ResponseEntity.noContent().build();
    }
}