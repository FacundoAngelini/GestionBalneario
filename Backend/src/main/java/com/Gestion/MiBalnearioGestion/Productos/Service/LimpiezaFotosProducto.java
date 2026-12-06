package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Borra en Cloudinary las fotos de productos que quedan sin uso, según cómo termina la transacción.
 *
 * - La foto anterior (al reemplazar o quitar) se borra recién después del commit: si la base se revierte,
 *   el producto sigue apuntando a ella.
 * - La foto recién subida se borra si la transacción se revierte, para no dejarla huérfana.
 *
 * Corre sincrónico y en el mismo hilo: {@code IImagenService.borrar} tiene @PreAuthorize y en otro hilo
 * no habría usuario. Una falla al borrar solo se registra: el producto ya quedó guardado (o revertido)
 * y lo único que se pierde es espacio en Cloudinary.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LimpiezaFotosProducto {

    private final IImagenService imagenService;

    /** Borra la foto cuando la transacción actual se confirma. Sin transacción, la borra en el momento. */
    public void borrarDespuesDelCommit(String idCloudinary) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            borrarSinFallar(idCloudinary);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                borrarSinFallar(idCloudinary);
            }
        });
    }

    /** Borra la foto si la transacción actual se revierte. Sin transacción no hay nada que revertir. */
    public void borrarSiSeRevierte(String idCloudinary) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado == STATUS_ROLLED_BACK) {
                    borrarSinFallar(idCloudinary);
                }
            }
        });
    }

    private void borrarSinFallar(String idCloudinary) {
        try {
            imagenService.borrar(idCloudinary);
        } catch (RuntimeException e) {
            log.warn("No se pudo borrar la foto {} de Cloudinary; queda huérfana", idCloudinary, e);
        }
    }
}
