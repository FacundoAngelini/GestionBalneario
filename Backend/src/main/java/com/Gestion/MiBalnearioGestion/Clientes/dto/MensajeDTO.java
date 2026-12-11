package com.Gestion.MiBalnearioGestion.Clientes.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Mensaje de confirmación")
public record MensajeDTO(@Schema(description = "Texto para mostrar al usuario") String mensaje) {}
