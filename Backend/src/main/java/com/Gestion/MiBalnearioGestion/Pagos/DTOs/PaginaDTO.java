package com.Gestion.MiBalnearioGestion.Pagos.DTOs;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/** Página de resultados con forma propia: no se serializa PageImpl (no hay configuración de Spring Data Web). */
public record PaginaDTO<T>(
        List<T> contenido,
        int pagina,
        int tamanio,
        long totalElementos,
        int totalPaginas
) {
    public static <E, T> PaginaDTO<T> de(Page<E> page, Function<E, T> mapeo) {
        return new PaginaDTO<>(page.getContent().stream().map(mapeo).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
