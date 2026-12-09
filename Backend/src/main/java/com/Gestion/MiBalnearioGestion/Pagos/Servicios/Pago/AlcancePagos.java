package com.Gestion.MiBalnearioGestion.Pagos.Servicios.Pago;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.Enum.ETipoPago;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Qué pagos puede ver el usuario actual en el listado y el detalle de pagos (C.7), además del @PreAuthorize:
 * ADMIN y GERENTE, todos; ADMINISTRACION, los de reservas; CAJERO, los de pedidos (como en AlcancePedidos,
 * administración no opera pedidos).
 */
@Component
public class AlcancePagos {

    private static final Set<String> SIN_RESTRICCION = Set.of("ROLE_ADMIN", "ROLE_GERENTE");

    /** Tipos de pago visibles; vacío = ninguno. */
    public Set<ETipoPago> tiposPermitidos() {
        Set<String> roles = rolesActuales();
        if (roles.stream().anyMatch(SIN_RESTRICCION::contains)) {
            return EnumSet.allOf(ETipoPago.class);
        }
        Set<ETipoPago> tipos = EnumSet.noneOf(ETipoPago.class);
        if (roles.contains("ROLE_ADMINISTRACION")) {
            tipos.add(ETipoPago.RESERVA);
        }
        if (roles.contains("ROLE_CAJERO")) {
            tipos.add(ETipoPago.PEDIDO);
        }
        return tipos;
    }

    /** Email del cliente y datos de contacto de las devoluciones: solo ADMIN y GERENTE. */
    public boolean veDatosDeContacto() {
        return rolesActuales().stream().anyMatch(SIN_RESTRICCION::contains);
    }

    private Set<String> rolesActuales() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Set.of();
        }
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }
}
