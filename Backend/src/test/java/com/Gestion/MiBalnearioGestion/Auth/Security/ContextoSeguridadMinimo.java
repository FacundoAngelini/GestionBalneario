package com.Gestion.MiBalnearioGestion.Auth.Security;

import com.Gestion.MiBalnearioGestion.Auth.Autentificacion.RestAuthenticationEntryPoint;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtAuthenticationFilter;
import com.Gestion.MiBalnearioGestion.Auth.JWT.JwtService;
import com.Gestion.MiBalnearioGestion.Auth.JWT.TokenRevocadoServicio;
import com.Gestion.MiBalnearioGestion.MiBalnearioGestionApplication;
import jakarta.servlet.Filter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.mock;

/**
 * La seguridad real sin levantar la aplicación: SecurityConfig, el filtro JWT y las rutas de todos los
 * @RestController del proyecto. Los controladores son diferidos (lazyInit): se leen sus rutas, pero nunca se
 * crean, así que no hacen falta sus servicios, una base de datos ni ningún servicio externo.
 */
@Configuration
@EnableWebMvc
@EnableWebSecurity
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class})
@ComponentScan(basePackageClasses = MiBalnearioGestionApplication.class, lazyInit = true, useDefaultFilters = false,
        includeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, classes = RestController.class))
class ContextoSeguridadMinimo {

    /** El filtro real, con simulados que no son beans: si lo fueran, Spring intentaría completar sus @Value. */
    @Bean JwtAuthenticationFilter jwtAuthenticationFilter() {
        return new JwtAuthenticationFilter(mock(JwtService.class), mock(TokenRevocadoServicio.class));
    }
    @Bean UserDetailsService userDetailsService() { return mock(UserDetailsService.class); }

    /** Resultado de un pedido sin token: si la cadena de seguridad lo dejó llegar al controlador, y la respuesta. */
    record Resultado(boolean paso, MockHttpServletResponse respuesta) {}

    static Resultado pedirSinToken(Filter cadenaDeSeguridad, String metodo, String ruta) throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest(new MockServletContext(), metodo, ruta);
        pedido.setServletPath(ruta);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain destino = new MockFilterChain();
        cadenaDeSeguridad.doFilter(pedido, respuesta, destino);
        return new Resultado(destino.getRequest() != null, respuesta);
    }
}
