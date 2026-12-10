package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtAuthenticationFilter;
import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.RestAuthenticationEntryPoint;
import com.Gestion.MiBalnearioGestion.Common.Handlers.EscritorErrorJson;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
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
    @Bean
    public SecurityFilterChain filterChain (HttpSecurity http) throws
            Exception {
        http.csrf(csrf -> csrf.disable()).authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html"
                        ).permitAll()
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers("/api/v1/reservas/**").permitAll()
                        .requestMatchers("/api/v1/pagos/**").permitAll()
                        .requestMatchers("/api/v1/public/**").permitAll()
                        .requestMatchers("/api/v1/productos/**").permitAll()
                        .requestMatchers("/api/v1/pagos-reservas/**").authenticated()
                        .requestMatchers("/api/v1/pedidos/**").permitAll()
                        .requestMatchers("/api/v1/recursos/**").permitAll()
                        .requestMatchers("/api/v1/public/webhooks/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/temporada").permitAll()
                        // Galería: solo el listado es público; subir, quitar y portada piden sesión
                        .requestMatchers(HttpMethod.GET, "/api/v1/galeria").permitAll()
                        // Mapa: solo la lectura es pública; subir y quitar piden sesión
                        .requestMatchers(HttpMethod.GET, "/api/v1/mapa").permitAll()
                        .anyRequest().authenticated())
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
