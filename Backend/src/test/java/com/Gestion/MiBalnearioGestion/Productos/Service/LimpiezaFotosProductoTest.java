package com.Gestion.MiBalnearioGestion.Productos.Service;

import com.Gestion.MiBalnearioGestion.Common.Exepciones.ImagenExternaException;
import com.Gestion.MiBalnearioGestion.Common.Imagenes.IImagenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Cuándo se borran las fotos de productos en Cloudinary según cómo termina la transacción.
 * La transacción se simula con TransactionSynchronizationManager (sin base ni Spring).
 */
class LimpiezaFotosProductoTest {

    private IImagenService imagenes;
    private LimpiezaFotosProducto limpieza;

    @BeforeEach
    void preparar() {
        imagenes = mock(IImagenService.class);
        limpieza = new LimpiezaFotosProducto(imagenes);
    }

    @AfterEach
    void cerrarTransaccion() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /** Lo que hace Spring al confirmar: afterCommit y después afterCompletion(COMMITTED). */
    private static void confirmar() {
        var sincronizaciones = TransactionSynchronizationManager.getSynchronizations();
        sincronizaciones.forEach(TransactionSynchronization::afterCommit);
        sincronizaciones.forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
    }

    /** Lo que hace Spring al revertir: solo afterCompletion(ROLLED_BACK). */
    private static void revertir() {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
    }

    @Test
    void laAnteriorSeBorraRecienAlConfirmar() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarDespuesDelCommit("vieja");
        verifyNoInteractions(imagenes);

        confirmar();
        verify(imagenes).borrar("vieja");
    }

    @Test
    void laAnteriorNoSeBorraSiSeRevierte() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarDespuesDelCommit("vieja");
        revertir();

        verifyNoInteractions(imagenes);
    }

    @Test
    void laNuevaSeBorraSiSeRevierte() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarSiSeRevierte("nueva");
        verifyNoInteractions(imagenes);

        revertir();
        verify(imagenes).borrar("nueva");
    }

    @Test
    void laNuevaNoSeBorraSiSeConfirma() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarSiSeRevierte("nueva");
        confirmar();

        verifyNoInteractions(imagenes);
    }

    @Test
    void reemplazoConfirmadoBorraSoloLaAnterior() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarSiSeRevierte("nueva");
        limpieza.borrarDespuesDelCommit("vieja");
        confirmar();

        verify(imagenes).borrar("vieja");
        verify(imagenes, never()).borrar("nueva");
    }

    @Test
    void reemplazoRevertidoBorraSoloLaNueva() {
        TransactionSynchronizationManager.initSynchronization();

        limpieza.borrarSiSeRevierte("nueva");
        limpieza.borrarDespuesDelCommit("vieja");
        revertir();

        verify(imagenes).borrar("nueva");
        verify(imagenes, never()).borrar("vieja");
    }

    @Test
    void unaFallaDeCloudinaryDespuesDelCommitNoSePropaga() {
        TransactionSynchronizationManager.initSynchronization();
        doThrow(new ImagenExternaException("caído")).when(imagenes).borrar(anyString());

        limpieza.borrarDespuesDelCommit("vieja");

        assertDoesNotThrow(LimpiezaFotosProductoTest::confirmar);
        verify(imagenes).borrar("vieja");
    }

    @Test
    void sinTransaccionLaAnteriorSeBorraEnElMomentoYLaNuevaNo() {
        limpieza.borrarDespuesDelCommit("vieja");
        limpieza.borrarSiSeRevierte("nueva");

        verify(imagenes).borrar("vieja");
        verify(imagenes, never()).borrar("nueva");
    }
}
