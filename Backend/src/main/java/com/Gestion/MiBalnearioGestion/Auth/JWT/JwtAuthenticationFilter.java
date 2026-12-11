package com.Gestion.MiBalnearioGestion.Auth.JWT;

import com.Gestion.MiBalnearioGestion.Common.Handlers.EscritorErrorJson;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    static final String MENSAJE_TOKEN_INVALIDO = "Token JWT inválido o expirado";

    private final JwtService jwtService;
    private final TokenRevocadoServicio tokenRevocado;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        final String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7);
        try {
            if (!jwtService.esTokenDeAcceso(jwt)) {
                throw new JwtException("No es un token de acceso"); // refresh token, o token sin tipo
            }
            if (tokenRevocado.estaRevocado(jwt)) {
                throw new JwtException("Token revocado"); // el catch de abajo responde 401
            }
            if (tokenRevocado.emitidoAntesDelCorte(jwt)) {
                throw new JwtException("Token anterior al corte de sesiones"); // 401: el frontend cierra la sesión
            }
            if (tokenRevocado.esDeOtraCuenta(jwt)) {
                throw new JwtException("El token no corresponde a la cuenta"); // cambió el nombre de usuario
            }
            final String username = jwtService.extractUsername(jwt);
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

            if (username != null && authentication == null) {
                List<GrantedAuthority> authorities = jwtService.extractAuthorities(jwt);

                UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                        username, null, authorities);

                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }

        } catch (JwtException e) {
            EscritorErrorJson.escribir(request, response, HttpServletResponse.SC_UNAUTHORIZED, MENSAJE_TOKEN_INVALIDO);
            return;
        }
        filterChain.doFilter(request, response);
    }
}