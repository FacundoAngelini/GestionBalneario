package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

import java.util.UUID;

public record EstadoMesaDTO(
        UUID mesaPublicId,
        int numero,
        UUID cuentaPublicId,
        boolean cuentaCerrada
) {}
