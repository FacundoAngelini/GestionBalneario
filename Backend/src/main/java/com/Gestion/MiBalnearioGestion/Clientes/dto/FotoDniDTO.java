package com.Gestion.MiBalnearioGestion.Clientes.dto;

/** Bytes de una foto del DNI y su tipo real. Sale solo por el endpoint de la foto, nunca dentro de otro DTO. */
public record FotoDniDTO(byte[] contenido, String tipoContenido) {}
