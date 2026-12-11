package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtAuthenticationFilter;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.RestAuthenticationEntryPoint;
import com.Gestion.MiBalnearioGestion.Common.Handlers.EscritorErrorJson;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity
public class SecurityConfig {
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Login: primero se compara la contraseña y recién después se mira el estado de la cuenta.
     * El proveedor estándar revisa "deshabilitada" antes de la contraseña, y eso le contaba a
     * cualquiera con solo el nombre de usuario que la cuenta existe y está dada de baja (G.2).
     */
    @Bean
    public AuthenticationManager authenticationManager(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        return new ProviderManager(proveedorDeCredenciales(userDetailsService, passwordEncoder));
    }

    static DaoAuthenticationProvider proveedorDeCredenciales(UserDetailsService userDetailsService, PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(userDetailsService);
        proveedor.setPasswordEncoder(passwordEncoder);
        proveedor.setPreAuthenticationChecks(usuario -> { });
        proveedor.setPostAuthenticationChecks(new AccountStatusUserDetailsChecker());
        return proveedor;
    }

    /**
     * Las únicas rutas sin sesión, con su método exacto y sin comodines (E.1). Todo lo demás pide token.
     * Agregar una exige justificarla en docs/roles-y-permisos.md, sumarla a RutasPublicasTest y, si la
     * usa el frontend, a RUTAS_PUBLICAS de jwt.interceptors.ts.
     */
    private static final String[] POST_PUBLICOS = {
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/auth/contrasenia-olvidada",
            "/api/v1/auth/resetear-contrasenia",
            "/api/v1/auth/usuario-olvidado",
            "/api/v1/auth/reactivacion",
            // Lo llama Mercado Pago: la protección es la firma (WebhookFirmaValidador)
            "/api/v1/public/webhooks/mercadopago"
    };

    private static final String[] GET_PUBLICOS = {
            "/api/v1/productos/disponibles",
            "/api/v1/recursos/catalogo",
            "/api/v1/temporada",
            "/api/v1/galeria",
            "/api/v1/mapa"
    };

    /** Solo se abren con SWAGGER_ENABLED=true (desarrollo). */
    private static final String[] SWAGGER = {"/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"};

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           @Value("${springdoc.api-docs.enabled}") boolean swaggerHabilitado)
            throws Exception {
        http.csrf(csrf -> csrf.disable()).authorizeHttpRequests(auth -> {
                    if (swaggerHabilitado) {
                        auth.requestMatchers(HttpMethod.GET, SWAGGER).permitAll();
                    }
                    auth.requestMatchers(HttpMethod.POST, POST_PUBLICOS).permitAll()
                            .requestMatchers(HttpMethod.GET, GET_PUBLICOS).permitAll()
                            .anyRequest().authenticated();
                })
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(headers
                        ->headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                )
                .exceptionHandling(exception -> exception
                        .accessDeniedHandler(SecurityConfig::accesoDenegado)
                )
                .sessionManagement(manager ->
                        manager.sessionCreationPolicy(STATELESS))
                .addFilterBefore(jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e ->
                        e.authenticationEntryPoint(restAuthenticationEntryPoint));
        return http.build();
    }

    static final String MENSAJE_ACCESO_DENEGADO = "Acceso denegado. No tenés los permisos necesarios para este recurso.";

    /** 403 de la capa de seguridad, con la forma de ErrorResponse. */
    static void accesoDenegado(HttpServletRequest request, HttpServletResponse response,
                               AccessDeniedException accessDeniedException) throws IOException {
        EscritorErrorJson.escribir(request, response, HttpServletResponse.SC_FORBIDDEN, MENSAJE_ACCESO_DENEGADO);
    }
}
