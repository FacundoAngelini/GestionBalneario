package com.Gestion.MiBalnearioGestion.Pedidos.DTOs;

public record CotizacionEfectivoDTO(
        double subtotal,
        double descuentoPorcentaje,
        double descuentoMonto,
        double total
) {}
