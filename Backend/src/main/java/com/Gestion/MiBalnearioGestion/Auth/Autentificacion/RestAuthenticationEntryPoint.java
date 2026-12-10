package com.Gestion.MiBalnearioGestion.Auth.Autentificacion;

import com.Gestion.MiBalnearioGestion.Common.Handlers.EscritorErrorJson;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** 401 de la capa de seguridad, con la forma de ErrorResponse. Los textos son fijos: nunca el mensaje de la excepción. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {
    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException, ServletException {
        String errorMessage = switch (authException) {
            case BadCredentialsException badCredentialsException ->
                    "Credenciales inválidas";
            case DisabledException disabledException ->
                    "Cuenta deshabilitada";
            case LockedException lockedException ->
                    "Cuenta bloqueada";
            case AccountExpiredException accountExpiredException ->
                    "Cuenta expirada";
            case CredentialsExpiredException credentialsExpiredException
                    ->
                    "Credenciales expiradas";
            case InsufficientAuthenticationException
                         insufficientAuthenticationException ->
                    "Autenticación insuficiente";
            case AuthenticationServiceException
                         authenticationServiceException ->
                    "Error en el servicio de autenticación";
            default -> "Error de autenticación";
        };
        EscritorErrorJson.escribir(request, response, HttpServletResponse.SC_UNAUTHORIZED, errorMessage);
    }
}
