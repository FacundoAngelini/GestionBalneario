package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/** Se superó el límite de solicitudes de un endpoint público. La traduce el handler a 429. */
public class DemasiadasSolicitudesException extends RuntimeException {

    private final long segundosParaReintentar;

    public DemasiadasSolicitudesException(long segundosParaReintentar) {
        super("Hiciste demasiadas solicitudes. Probá de nuevo en unos minutos.");
        this.segundosParaReintentar = segundosParaReintentar;
    }

    public long getSegundosParaReintentar() {
        return segundosParaReintentar;
    }
}
