package com.Gestion.MiBalnearioGestion.Common.Exepciones;

/** La acción choca con el estado actual (por ejemplo, una solicitud ya resuelta o una pendiente repetida). 409. */
public class ConflictoException extends RuntimeException {
    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
