package com.Gestion.MiBalnearioGestion.Auth.Credenciales.Repositorio;

import java.util.UUID;

/** IDs públicos de la ficha de una cuenta; los dos en null si no tiene ficha (admin_supremo). */
public record IdentidadCuenta(UUID clientePublicId, UUID empleadoPublicId) {

    /** El mismo que JwtService.generateToken pone en el token: el del cliente y, si no hay, el del empleado. */
    public String publicId() {
        UUID id = clientePublicId != null ? clientePublicId : empleadoPublicId;
        return id == null ? null : id.toString();
    }
}
