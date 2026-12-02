package com.Gestion.MiBalnearioGestion.Pedidos.Servicios;

import com.Gestion.MiBalnearioGestion.Pedidos.Entity.Enum.ETipoPedido;
import com.Gestion.MiBalnearioGestion.Pedidos.Entity.PedidoEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class AlcancePedidos {

    private static final Set<String> SIN_RESTRICCION =
            Set.of("ROLE_ADMIN", "ROLE_GERENTE", "ROLE_CAJERO", "ROLE_COCINERO");

    /**
     * Optional vacío = sin restricción.
     * Con valor = solo esos tipos (un conjunto vacío significa ninguno).
     */
    public Optional<Set<ETipoPedido>> tiposPermitidos() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return Optional.empty(); // procesos automáticos, como el vencimiento de pedidos
        }

        Set<String> roles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        if (roles.stream().anyMatch(SIN_RESTRICCION::contains)) {
            return Optional.empty();
        }

        Set<ETipoPedido> tipos = EnumSet.noneOf(ETipoPedido.class);
        boolean restringido = false;

        if (roles.contains("ROLE_MOZO")) {
            tipos.add(ETipoPedido.MESA);
            restringido = true;
        }
        if (roles.contains("ROLE_REPARTIDOR")) {
            tipos.add(ETipoPedido.CARPA);
            tipos.add(ETipoPedido.SOMBRILLA);
            restringido = true;
        }
        if (roles.contains("ROLE_ADMINISTRACION")) {
            restringido = true; // no suma tipos: administración no opera pedidos
        }

        return restringido ? Optional.of(tipos) : Optional.empty();
    }

    /** Lanza 403 si el usuario actual no puede operar sobre este pedido. */
    public void verificar(PedidoEntity pedido) {
        tiposPermitidos().ifPresent(tipos -> {
            if (!tipos.contains(pedido.getTipoPedido())) {
                throw new AccessDeniedException(
                        "No tiene permisos sobre pedidos de tipo " + pedido.getTipoPedido());
            }
        });
    }
}