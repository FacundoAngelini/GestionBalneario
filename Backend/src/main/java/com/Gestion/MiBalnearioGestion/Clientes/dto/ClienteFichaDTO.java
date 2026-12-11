package com.Gestion.MiBalnearioGestion.Clientes.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Ficha de un cliente: sus datos, su usuario y sus reservas")
public record ClienteFichaDTO(
        @JsonUnwrapped ClienteResponse cliente,
        @Schema(description = "Usuario de la cuenta", example = "juan.perez") String nombreUsuario,
        @Schema(description = "Reservas pendientes o confirmadas") List<ReservaResumenDTO> reservasActivas,
        @Schema(description = "Cantidad de reservas anteriores", example = "3") int reservasAnteriores,
        @Schema(description = "Las reservas anteriores más recientes") List<ReservaResumenDTO> ultimasAnteriores
) {}